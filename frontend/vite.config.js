import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

const LOCAL_HOSTS = ['localhost', '127.0.0.1', '0.0.0.0', '[::1]']

// A production bundle must point at the deployed API. Set FINTRACK_ALLOW_LOCAL_API=true only to build a
// bundle for local preview against a local backend.
function assertProductionApiUrl(env) {
  if (process.env.FINTRACK_ALLOW_LOCAL_API === 'true') return

  const value = (env.VITE_API_BASE_URL ?? '').trim()
  const fail = (reason) => {
    throw new Error(
      `\n[FinTrack] ${reason}\n` +
        'Set VITE_API_BASE_URL to the deployed backend, e.g. https://fintrack-api.onrender.com ' +
        '(Vercel: Project Settings -> Environment Variables).\n',
    )
  }

  if (!value) fail('VITE_API_BASE_URL is missing for the production build.')
  let url
  try {
    url = new URL(value)
  } catch {
    fail(`VITE_API_BASE_URL is not a valid URL: "${value}".`)
  }
  if (LOCAL_HOSTS.includes(url.hostname)) fail('VITE_API_BASE_URL points to localhost.')
  if (url.protocol !== 'https:') fail('VITE_API_BASE_URL must use https:// in production.')
}

// The backend allows CORS for http://localhost:5173, so the dev port is fixed.
export default defineConfig(({ command, mode }) => {
  if (command === 'build' && mode === 'production') {
    assertProductionApiUrl({ ...loadEnv(mode, process.cwd(), 'VITE_'), ...process.env })
  }

  return {
    plugins: [react(), tailwindcss()],
    server: { port: 5173, strictPort: true },
    preview: { port: 5173, strictPort: true },
  }
})
