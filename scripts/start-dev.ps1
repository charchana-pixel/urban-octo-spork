<#
.SYNOPSIS
  Starts the FinTrack backend (Spring Boot, dev profile) and frontend (Vite) for local development.

.DESCRIPTION
  - Finds a Java 17+ runtime: -JavaHome, then $env:JAVA_HOME, then `java` on PATH, then common install folders.
  - Starts each server in its own PowerShell window (close the window or use -Stop to end it).
  - Installs frontend dependencies on first run.
  - Waits until both servers answer, then prints the URLs.

.PARAMETER JavaHome
  JDK/JRE folder to use. Overrides $env:JAVA_HOME.

.PARAMETER WindowsTrustStore
  Makes Maven (and npm, on Node 22+) trust the Windows certificate store. Use this on networks that
  inspect TLS (corporate proxies) when you see "PKIX path building failed" or certificate errors.

.PARAMETER BackendPort
  Backend port (default 8080). The frontend is pointed at it automatically via VITE_API_BASE_URL.

.PARAMETER OpenBrowser
  Opens the frontend in the default browser once it is ready.

.PARAMETER Stop
  Stops the servers previously started by this script (only those processes) and exits.

.EXAMPLE
  .\scripts\start-dev.ps1
.EXAMPLE
  .\scripts\start-dev.ps1 -JavaHome "C:\path\to\jdk-17" -WindowsTrustStore -OpenBrowser
.EXAMPLE
  .\scripts\start-dev.ps1 -Stop
#>
[CmdletBinding()]
param(
    [string]$JavaHome,
    [switch]$WindowsTrustStore,
    [switch]$OpenBrowser,
    [ValidateRange(1024, 65535)][int]$BackendPort = 8080,
    [switch]$Stop
)

$ErrorActionPreference = 'Stop'

$RepoRoot = Split-Path -Parent $PSScriptRoot
$FrontendDir = Join-Path $RepoRoot 'frontend'
$StateDir = Join-Path $RepoRoot '.local'            # git-ignored
$PidFile = Join-Path $StateDir 'dev-processes.json'
$FrontendPort = 5173                                # fixed: the backend CORS default allows this origin
$MinJava = 17

function Write-Step($message) { Write-Host "==> $message" -ForegroundColor Cyan }
function Fail($message) { Write-Host "ERROR: $message" -ForegroundColor Red; exit 1 }

function Test-PortInUse([int]$Port) {
    [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Stop-Started {
    if (-not (Test-Path $PidFile)) { Write-Host 'No servers recorded by this script.'; return }
    $recorded = Get-Content $PidFile -Raw | ConvertFrom-Json
    foreach ($entry in @($recorded)) {
        # Only stop a process if it still has the start time recorded (guards against PID reuse)
        $proc = Get-Process -Id $entry.Pid -ErrorAction SilentlyContinue
        if ($proc -and $proc.StartTime.ToString('o') -eq $entry.StartTime) {
            & taskkill.exe /PID $entry.Pid /T /F | Out-Null
            Write-Host "Stopped $($entry.Name) (PID $($entry.Pid))."
        } else {
            Write-Host "$($entry.Name) is no longer running."
        }
    }
    Remove-Item $PidFile -Force
}

if ($Stop) { Stop-Started; exit 0 }

# ---------- Java discovery ----------
function Get-JavaMajor([string]$Home_) {
    $exe = Join-Path $Home_ 'bin\java.exe'
    if (-not (Test-Path $exe)) { return $null }
    $previous = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try {
        $line = (& $exe -version 2>&1 | Select-Object -First 1).ToString()
    } finally { $ErrorActionPreference = $previous }
    if ($line -match '"(\d+)(?:\.(\d+))?') {
        if ($Matches[1] -eq '1') { return [int]$Matches[2] }   # legacy "1.8" style
        return [int]$Matches[1]
    }
    return $null
}

function Find-JavaHome {
    $candidates = New-Object System.Collections.Generic.List[string]
    if ($JavaHome) { $candidates.Add($JavaHome) }
    elseif ($env:JAVA_HOME) { $candidates.Add($env:JAVA_HOME) }

    if (-not $JavaHome) {
        $onPath = Get-Command java.exe -ErrorAction SilentlyContinue
        if ($onPath) { $candidates.Add((Split-Path -Parent (Split-Path -Parent $onPath.Source))) }

        $roots = @(
            "$env:ProgramFiles\Java", "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Microsoft",
            "$env:ProgramFiles\Amazon Corretto", "$env:ProgramFiles\Zulu", "$env:ProgramFiles\BellSoft",
            "$env:USERPROFILE\.jdks", "$env:USERPROFILE\scoop\apps"
        )
        foreach ($root in $roots) {
            if ($root -and (Test-Path $root)) {
                Get-ChildItem $root -Directory -ErrorAction SilentlyContinue | ForEach-Object { $candidates.Add($_.FullName) }
            }
        }
        # JRE bundled with the VS Code / Cursor "Language Support for Java" extension
        foreach ($ext in @("$env:USERPROFILE\.vscode\extensions", "$env:USERPROFILE\.cursor\extensions")) {
            if (Test-Path $ext) {
                Get-ChildItem $ext -Directory -Filter 'redhat.java-*' -ErrorAction SilentlyContinue | ForEach-Object {
                    $jre = Join-Path $_.FullName 'jre'
                    if (Test-Path $jre) { Get-ChildItem $jre -Directory | ForEach-Object { $candidates.Add($_.FullName) } }
                }
            }
        }
    }

    foreach ($candidate in $candidates) {
        $major = Get-JavaMajor $candidate
        if ($major -and $major -ge $MinJava) { return @{ Home = $candidate; Major = $major } }
    }
    return $null
}

Write-Step 'Checking prerequisites'
$java = Find-JavaHome
if (-not $java) {
    Fail "No Java $MinJava+ found. Install a JDK, or pass -JavaHome <folder> / set JAVA_HOME."
}
Write-Host "Java $($java.Major): $($java.Home)"

$node = Get-Command node.exe -ErrorAction SilentlyContinue
if (-not $node) { Fail 'Node.js was not found on PATH. Install Node.js 20.19+ or 22+ (LTS).' }
$nodeVersion = [version]((& node.exe -v).TrimStart('v'))
Write-Host "Node $nodeVersion"
if ($nodeVersion -lt [version]'20.19.0') { Fail 'Node.js 20.19+ or 22+ is required by the frontend (Vite 8).' }

foreach ($port in @($BackendPort, $FrontendPort)) {
    if (Test-PortInUse $port) { Fail "Port $port is already in use. Stop the other process (or run with -Stop if this script started it)." }
}

# ---------- Environment for the child processes ----------
$mavenOpts = $env:MAVEN_OPTS
$nodeOpts = $env:NODE_OPTIONS
if ($WindowsTrustStore) {
    Write-Host 'Using the Windows certificate store for Maven' -NoNewline
    $mavenOpts = ("$mavenOpts -Djavax.net.ssl.trustStoreType=WINDOWS-ROOT -Djavax.net.ssl.trustStore=NUL").Trim()
    if ($nodeVersion.Major -ge 22) {
        $nodeOpts = ("$nodeOpts --use-system-ca").Trim()
        Write-Host ' and npm.'
    } else {
        Write-Host ' (npm: Node < 22 has no system-CA option; set NODE_EXTRA_CA_CERTS if needed).'
    }
}

function Quote([string]$text) { "'" + $text.Replace("'", "''") + "'" }

function Start-Window([string]$Name, [string]$WorkDir, [string]$Command, [string[]]$ExtraEnv = @()) {
    $script = @(
        "`$Host.UI.RawUI.WindowTitle = $(Quote "FinTrack $Name")"
        "`$env:JAVA_HOME = $(Quote $java.Home)"
        "`$env:PATH = $(Quote (Join-Path $java.Home 'bin')) + ';' + `$env:PATH"
        "`$env:MAVEN_OPTS = $(Quote $mavenOpts)"
        "`$env:NODE_OPTIONS = $(Quote $nodeOpts)"
        $ExtraEnv
        "Set-Location -LiteralPath $(Quote $WorkDir)"
        $Command
    ) -join "`n"
    $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($script))
    $proc = Start-Process powershell.exe -ArgumentList '-NoExit', '-NoProfile', '-EncodedCommand', $encoded -PassThru
    return [pscustomobject]@{ Name = $Name; Pid = $proc.Id; StartTime = $proc.StartTime.ToString('o') }
}

function Wait-ForUrl([string]$Url, [int]$TimeoutSeconds, [string]$Label) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $null = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
            return $true
        } catch {
            # Any HTTP response (even 401/403) means the server is up
            if ($_.Exception.Response) { return $true }
            Start-Sleep -Seconds 2
        }
    }
    Write-Host "$Label did not respond within $TimeoutSeconds seconds - check its window for errors." -ForegroundColor Yellow
    return $false
}

# ---------- Start ----------
New-Item -ItemType Directory -Force $StateDir | Out-Null
$started = @()

Write-Step 'Starting backend (profile: dev, H2 file database)'
$started += Start-Window 'Backend' $RepoRoot '& .\mvnw.cmd spring-boot:run' @(('$env:SERVER_PORT = ''{0}''' -f $BackendPort))

if (-not (Test-Path (Join-Path $FrontendDir 'node_modules'))) {
    Write-Step 'Installing frontend dependencies (first run)'
    $previous = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    $savedNodeOptions = $env:NODE_OPTIONS
    if ($nodeOpts) { $env:NODE_OPTIONS = $nodeOpts }
    Push-Location $FrontendDir
    try { & npm.cmd install --no-audit --no-fund } finally { Pop-Location; $env:NODE_OPTIONS = $savedNodeOptions; $ErrorActionPreference = $previous }
    if ($LASTEXITCODE -ne 0) { ConvertTo-Json -InputObject @($started) | Set-Content $PidFile; Fail 'npm install failed (backend window left running; use -Stop).' }
}

Write-Step 'Starting frontend (Vite dev server)'
$started += Start-Window 'Frontend' $FrontendDir '& npm.cmd run dev' @(('$env:VITE_API_BASE_URL = ''http://localhost:{0}''' -f $BackendPort))

ConvertTo-Json -InputObject @($started) | Set-Content $PidFile

Write-Step 'Waiting for the servers (the first backend start compiles the project and can take a minute)'
$backendUp = Wait-ForUrl "http://localhost:$BackendPort/auth/login" 180 'Backend'
$frontendUp = Wait-ForUrl "http://localhost:$FrontendPort/" 60 'Frontend'

Write-Host ''
Write-Host "Frontend : http://localhost:$FrontendPort $(if ($frontendUp) { '(ready)' } else { '(not ready)' })"
Write-Host "Backend  : http://localhost:$BackendPort $(if ($backendUp) { '(ready)' } else { '(not ready)' })"
Write-Host "Swagger  : http://localhost:$BackendPort/swagger-ui/index.html"
Write-Host 'Stop both with: .\scripts\start-dev.ps1 -Stop'

if ($OpenBrowser -and $frontendUp) { Start-Process "http://localhost:$FrontendPort/" }
if (-not ($backendUp -and $frontendUp)) { exit 1 }

