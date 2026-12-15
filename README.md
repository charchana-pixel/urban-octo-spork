# 💰 Expense Tracker API

A secure, RESTful Expense Tracker application built with Spring Boot. Users can register, log in using JWT authentication, and securely manage their personal expenses.

---

## 🚀 Features

- User Registration & Login
- JWT Authentication
- BCrypt Password Encryption
- Spring Security
- CRUD Operations for Expenses
- Income tracking, monthly budgets, financial dashboard and monthly history
- User-specific Expense Management
- Pagination & Sorting
- Global Exception Handling
- Request Validation
- Swagger API Documentation
- DTO Mapping using MapStruct
- SLF4J Logging

---

## 🛠 Tech Stack

- Java 17+ (project targets Java 17; verified on Java 25)
- Spring Boot 3.5
- Spring Security
- Spring Data JPA
- H2 embedded database (dev and test); PostgreSQL (Neon) with Flyway migrations in production
- JWT (JJWT)
- MapStruct
- Swagger / OpenAPI
- Maven

---

## 📂 Project Structure

```
src
 ├── config
 ├── controller
 ├── dto
 ├── entity
 ├── exception
 ├── mapper
 ├── repository
 ├── security
 └── service
```

---

## 🔐 Authentication Flow

1. Register a new user
2. Login with username & password
3. Receive JWT Token
4. Authorize using Swagger or Postman
5. Access protected APIs

---

## 📌 API Endpoints

### Authentication

| Method | Endpoint |
|---------|----------|
| POST | /auth/register |
| POST | /auth/login |

### Expenses

| Method | Endpoint |
|---------|----------|
| GET | /expenses |
| GET | /expenses/{id} |
| POST | /expenses |
| PUT | /expenses |
| DELETE | /expenses/{id} |
| GET | /expenses/summary |

### Incomes

All income endpoints are scoped to the authenticated user. Another user's record returns `404`.
Categories are normalized to upper case (e.g. `SALARY`, `FREELANCE`, `BONUS`, `BUSINESS`, `INVESTMENT`, `OTHERS`).

| Method | Endpoint | Notes |
|--------|----------|-------|
| POST | /incomes | Returns `201` with the created income |
| GET | /incomes | Params: `page` (0), `size` (1-100, default 10), `sortBy` (`id,title,category,amount,date`, default `date`), `direction` (`asc`/`desc`, default `desc`), optional `year` (2000-2100) and `month` (1-12; requires `year`) |
| GET | /incomes/{id} | |
| PUT | /incomes/{id} | Body as for `POST` |
| DELETE | /incomes/{id} | |

Request body (`POST` / `PUT`): `{"title": "Monthly salary", "category": "salary", "amount": 85000.00, "date": "2026-12-01"}`
(`amount` > 0 with at most 2 decimals, `date` not in the future).

### Monthly budgets

One budget per user per month (database unique constraint).

| Method | Endpoint | Notes |
|--------|----------|-------|
| GET | /budgets | All budgets, newest month first |
| GET | /budgets/{year}/{month} | `404` if no budget is set |
| PUT | /budgets/{year}/{month} | Creates or updates. Body: `{"amount": 40000.00}` |
| DELETE | /budgets/{year}/{month} | |

Example response of `PUT /budgets/2026/12`: `{"id": 4, "year": 2026, "month": 12, "amount": 40000.00}`

### Financial dashboard

| Method | Endpoint | Notes |
|--------|----------|-------|
| GET | /dashboard/summary?year=2026&month=12 | `year` and `month` default to the current month |
| GET | /dashboard/history?months=6 | `months` 1-12 (default 6), oldest first, includes empty months |

Rules: `remainingBalance = income - expenses`; `remainingBudget = budget - expenses`;
`budgetUtilizationPercent = expenses / budget * 100` (2 decimals, HALF_UP).
`budgetStatus`: `NOT_SET` (no budget), `WITHIN_BUDGET` (< 80%), `APPROACHING_LIMIT` (80% to < 100%),
`LIMIT_REACHED` (exactly 100%), `EXCEEDED` (> 100%).
Monthly ranges are start-inclusive and end-exclusive. When no budget is set, `monthlyBudget`,
`remainingBudget` and `budgetUtilizationPercent` are `null`.

`GET /dashboard/summary?year=2026&month=12` (local demo data):

```json
{
  "year": 2026,
  "month": 12,
  "totalIncome": 109984.00,
  "totalExpenses": 20253.00,
  "remainingBalance": 89731.00,
  "monthlyBudget": 18500.00,
  "remainingBudget": -1753.00,
  "budgetUtilizationPercent": 109.48,
  "budgetStatus": "EXCEEDED",
  "expenseCount": 3,
  "incomeCount": 5,
  "expenseByCategory": { "RENT": 18000.00, "OTHERS": 2085.00, "FOOD": 168.00 },
  "incomeByCategory": { "SALARY": 85000.00, "FREELANCE": 17152.00, "BUSINESS": 5373.00, "INVESTMENT": 1459.00, "OTHERS": 1000.00 }
}
```

`GET /dashboard/history?months=2`:

```json
[
  { "year": 2026, "month": 11, "period": "2026-11", "income": 108021.00, "expenses": 30703.00, "remainingBalance": 77318.00 },
  { "year": 2026, "month": 12, "period": "2026-12", "income": 109984.00, "expenses": 20253.00, "remainingBalance": 89731.00 }
]
```

---

## 📖 Swagger

```
http://localhost:8080/swagger-ui/index.html
```

---

## ⚙️ Run Locally

Clone the project

```bash
git clone https://github.com/archanahuman/expense-tracker-api.git
```

Go to project folder

```bash
cd expense-tracker-api
```

Requirements: JDK 17 or newer (verified with Java 25). No database server or Docker is needed.

Run (uses the Maven wrapper; the `dev` profile is the default)

```bash
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

Run the tests (isolated in-memory H2, `test` profile)

```bash
./mvnw test
```

### Profiles and configuration

| Profile | Database | Notes |
|---------|----------|-------|
| `dev` (default) | File-based H2 in `./data/` (persists across restarts) | Seeds demo data, auto-generates a JWT key in `.local/` |
| `test` | In-memory H2, recreated per test context | Random JWT secret per run, no seeding |
| `prod` | PostgreSQL from `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (schema by Flyway) | Validated at startup, `JWT_SECRET` and `CORS_ALLOWED_ORIGINS` mandatory, no seeding, Swagger disabled – see *Production Deployment* |

Select a profile with `SPRING_PROFILES_ACTIVE=prod`. Secrets are never stored in tracked files.
Copy `.env.example` to `.env` (gitignored) and fill in values; the app loads `./.env` automatically.
Alternatively set real environment variables, e.g. in PowerShell: `$env:JWT_SECRET="<min 32 chars>"`.

| Variable | Purpose |
|----------|---------|
| `JWT_SECRET` | JWT signing secret (min 32 chars). Required in `prod`; optional in `dev` |
| `JWT_EXPIRATION_MS` | Token lifetime in ms (default 3600000) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed origins (dev default: `http://localhost:5173`) |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Production database (prod profile) |

### Local-development-only demo accounts

The `dev` profile seeds two demo users (about 30 INR expenses each over the last ~90 days, plus incomes and
monthly budgets for the last three months with different utilization levels). Each dataset is only created
when missing, so restarts never duplicate data and existing expenses are kept.
These credentials are for local development and must never be used anywhere else.

| Username | Password |
|----------|----------|
| `demo_alice` | `DemoAlice#2026` |
| `demo_bob` | `DemoBob#2026` |

To reset local data, stop the app and delete the `data/` folder.

- App: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui/index.html (log in via `POST /auth/login`, then click **Authorize** and paste the token)

---

## 🖥️ FinTrack Frontend

A React single-page app in [`frontend/`](frontend) that consumes this API: dashboard, expenses, income,
monthly budgets and reports, with INR (Indian numbering) formatting.

**Stack:** React 19, Vite, Tailwind CSS v4, React Router, Axios, Recharts, Lucide React (JavaScript, no TypeScript).

### Run locally

Requires Node.js 20.19+ or 22+ (LTS; `engines` in `package.json`, Vite 8) and the backend running on port 8080 (see *Run Locally* above).

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173
```

| Script | Purpose |
|--------|---------|
| `npm run dev` | Dev server on port **5173** (fixed, because the backend's dev CORS allows exactly this origin) |
| `npm run build` | Production build into `frontend/dist` |
| `npm run preview` | Serve the production build locally (also port 5173) |
| `npm run lint` | ESLint |

Sign in with a demo account listed above, or register a new user.

### One-command start on Windows (`scripts/start-dev.ps1`)

Starts the backend (`dev` profile, H2 file database) and the frontend, each in its own PowerShell window,
and waits until both respond. Run it from the repository root in PowerShell:

```powershell
.\scripts\start-dev.ps1                       # start both
.\scripts\start-dev.ps1 -Stop                 # stop the servers this script started
```

If scripts are blocked on your machine, run it as
`powershell -ExecutionPolicy Bypass -File .\scripts\start-dev.ps1`.

| Option | Description |
|--------|-------------|
| `-JavaHome <folder>` | JDK/JRE to use. Otherwise the script uses `JAVA_HOME`, then `java` on `PATH`, then common install folders (Program Files, `~/.jdks`, the Java extension bundled with VS Code/Cursor). Java 17+ is required. |
| `-WindowsTrustStore` | Trust the Windows certificate store for Maven (and npm on Node 22+). Use it behind corporate TLS inspection when Maven fails with `PKIX path building failed`. It sets `MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT -Djavax.net.ssl.trustStore=NUL` for the backend window only. |
| `-BackendPort <port>` | Backend port (default 8080); the frontend is pointed at it through `VITE_API_BASE_URL`. |
| `-OpenBrowser` | Open http://localhost:5173 when ready. |
| `-Stop` | Stop only the processes started by the script (recorded in the git-ignored `.local/dev-processes.json`). |

The script checks that Java 17+ and Node.js 20.19+/22+ are present, refuses to start if port 8080 or 5173 is
already in use, and runs `npm install` on the first run. The first backend start compiles the project and can take
a minute or two. Both ports are free again after `-Stop`.

### Browser smoke test

`frontend/e2e/smoke.mjs` is a Playwright script (`playwright-core`, driving an already-installed Edge or Chrome;
no browser download) that checks the main workflows end to end against the real backend: authentication,
income / expense / budget CRUD, filters, dashboard calculations (checked against known figures and the
`/dashboard/summary` API), cross-user isolation, session loss on refresh and the mobile layout.

```powershell
# backend (dev profile) and frontend must be running, e.g. via scripts\start-dev.ps1
cd frontend
npm run test:e2e                      # prints PASS/FAIL per check, exit code 1 on any failure
```

Optional environment variables: `E2E_BASE_URL` (default `http://localhost:5173`), `E2E_API_URL`
(`http://localhost:8080`), `E2E_BROWSER` (`msedge` default, `chrome` or `chromium`), `E2E_HEADED=1`, plus
`E2E_ALICE_PASSWORD` / `E2E_BOB_PASSWORD` / `E2E_SMOKE_PASSWORD` if you changed the dev passwords. The test uses
its own throwaway `smoke_user` (created on first run, because the API has no delete-user endpoint), removes the
records it creates, and never changes the seeded demo users. Run it only against a **dev** backend.

### Configuration

Copy `frontend/.env.example` to `frontend/.env` to override defaults. Only `VITE_`-prefixed values are
embedded in the browser bundle, so **never put secrets in them**.

| Variable | Default | Description |
|----------|---------|-------------|
| `VITE_API_BASE_URL` | `http://localhost:8080` | Base URL of the backend API |

The backend must list the frontend origin in `CORS_ALLOWED_ORIGINS`.

### Authentication behaviour

The JWT is kept **in memory only** (not in `localStorage`/`sessionStorage`) and passwords are never stored.
A page refresh or a new tab therefore requires signing in again. Expired or rejected tokens (HTTP 401)
sign the user out automatically with a message.

### Notes and limitations

- The expense filter endpoints return unpaged lists and cannot be combined (except category + minimum
  amount), so the UI offers one filter at a time and sorts/paginates those results in the browser.
- Report category breakdowns are summed in the browser from the per-month dashboard summaries
  (the API has no range endpoint); history is limited to 12 months by the backend.
- `frontend/vercel.json` rewrites all routes to `index.html` for Vercel. Set `VITE_API_BASE_URL` to the
  deployed backend URL in the Vercel project settings.

---

## 🚀 Production Deployment (Neon + Render + Vercel)

| Part | Platform | Files |
|------|----------|-------|
| Database | Neon PostgreSQL (free) | `src/main/resources/db/migration/V1__initial_schema.sql` (Flyway) |
| Backend | Render free web service, Docker | `Dockerfile`, `.dockerignore`, `render.yaml` |
| Frontend | Vercel (Node.js 22) | `frontend/vercel.json`, `frontend/.nvmrc`, `engines` in `frontend/package.json` |

Deploy in this order: database, then backend, then frontend, then set the backend CORS origin to the final
frontend URL. Run `.\mvnw.cmd test` locally first; the Docker build does not run the tests.

### 1. Neon database

1. Create a free project at [neon.tech](https://neon.tech). Choose the region closest to the Render region
   (e.g. AWS Asia Pacific (Singapore) together with Render *Singapore*).
2. Keep the default database (or create one named `fintrack`) and its owner role.
3. Open **Connect**, select the role and database, and copy the connection details. Neon shows a URL like
   `postgresql://<user>:<password>@<endpoint>.neon.tech/<database>?sslmode=require`. The app needs it split
   into JDBC form:

   ```
   DB_URL=jdbc:postgresql://<endpoint>.neon.tech/<database>?sslmode=require
   DB_USERNAME=<user>
   DB_PASSWORD=<password>
   ```

   The user and password are **not** put into `DB_URL`. `sslmode=require` is mandatory (the app refuses to
   start without TLS). The direct (non-pooled) endpoint is recommended because Flyway runs migrations on it.

### 2. Render backend

**Option A – Blueprint:** Render Dashboard → **New → Blueprint** → select this repository. `render.yaml`
creates `fintrack-api` as a Docker web service on the **free** plan with the health check `/health` and
asks for each secret (`JWT_SECRET` is generated by Render).

**Option B – manual:** **New → Web Service** → this repository →

| Setting | Value |
|---------|-------|
| Language / Runtime | Docker |
| Branch | your deployment branch |
| Root directory | *(empty – repository root)* |
| Dockerfile path | `./Dockerfile` |
| Instance type | **Free** |
| Health check path | `/health` (Advanced) |

Environment variables (Render → service → **Environment**). Placeholders only – never commit real values:

| Variable | Example | Notes |
|----------|---------|-------|
| `SPRING_PROFILES_ACTIVE` | `prod` | The Docker image already forces `prod`; set it anyway for clarity |
| `DB_URL` | `jdbc:postgresql://<endpoint>.neon.tech/<database>?sslmode=require` | |
| `DB_USERNAME` | `<neon-role>` | |
| `DB_PASSWORD` | `<neon-password>` | |
| `JWT_SECRET` | output of `openssl rand -base64 48` | ≥ 32 random characters; placeholders are rejected |
| `CORS_ALLOWED_ORIGINS` | `https://<your-app>.vercel.app` | Exact `https://` origins, comma-separated, no trailing slash, no `*` |
| `PORT` | *(set by Render)* | Do not set manually |
| `JWT_EXPIRATION_MS` | `3600000` | Optional |
| `DB_POOL_SIZE` | `3` | Optional (Neon free allows far more, but 3 is plenty here) |
| `RATE_LIMIT_TRUSTED_PROXIES` | `1` | Optional; number of proxies whose `X-Forwarded-For` entry is trusted |
| `JAVA_TOOL_OPTIONS` | *(image default)* | Optional JVM override, see Troubleshooting |

At startup the app validates this configuration and stops with a list of the missing/unsafe variable
**names** (values are never logged), for example when `JWT_SECRET` is missing or CORS contains `*`.
It also refuses to run the `dev` profile on Render.

### 3. Database migrations

Migrations run automatically: on every start in the `prod` profile Flyway applies pending scripts from
`src/main/resources/db/migration` before Hibernate validates the schema (`ddl-auto=validate`). The first
deploy creates all tables; nothing is seeded (register your first user in the app).

To change the schema later, add a new file such as `V2__add_notes_to_expense.sql` – never edit an applied
migration (Flyway validates checksums and the app would refuse to start). Applied migrations are listed in
the `flyway_schema_history` table (Neon → SQL Editor: `SELECT * FROM flyway_schema_history;`).

### 4. Vercel frontend

1. Vercel → **Add New → Project** → import this repository.
2. **Root Directory:** `frontend` (Framework Preset: Vite; build `npm run build`, output `dist` – also set in
   `vercel.json`).
3. **Node.js version:** 22.x (taken from `engines` in `package.json`; can also be set under Settings → Build).
4. **Environment variable** (Production and Preview): `VITE_API_BASE_URL=https://<your-service>.onrender.com`
   (no trailing slash). This value is public – it is compiled into the JavaScript bundle. **Never** add
   database credentials or `JWT_SECRET` to Vercel.
5. Deploy. The build fails on purpose with a `[FinTrack] ...` message if `VITE_API_BASE_URL` is missing,
   points to localhost or is not `https://`.

Then set the backend's `CORS_ALLOWED_ORIGINS` to the Vercel production URL (e.g.
`https://<your-app>.vercel.app`, plus any custom domain, comma-separated) and redeploy the Render service.
Preview deployments use other URLs; add them explicitly if you want them to reach the API.

Locally, `npm run dev` and the smoke test are unaffected. To build a production bundle against a local
backend for `npm run preview`, use `FINTRACK_ALLOW_LOCAL_API=true` with
`VITE_API_BASE_URL=http://localhost:8080`. Local development with newer Node versions works; npm only prints
an `EBADENGINE` warning because `engines` pins Vercel to 22.x.

### 5. Health checks and logs

- `GET https://<your-service>.onrender.com/health` → `{"status":"UP"}`. It does not touch the database, so it
  never wakes a suspended Neon compute or reveals details.
- Render → service → **Logs**: look for `The following 1 profile is active: "prod"`, Flyway's
  `Successfully applied 1 migration` (first deploy) or `Schema ... is up to date`, then `Started ExpenseTrackerApplication`.
- Render → **Events** shows deploys, health-check failures and restarts; **Metrics** shows memory use.
- Neon → **Monitoring** shows connections and compute activity.
- Smoke-check from a terminal: register and log in at the deployed frontend, or call
  `POST /auth/login` – a wrong password returns `401`, repeated attempts eventually `429` with `Retry-After`.

### Production security summary

- Production profile only: Flyway + `ddl-auto=validate`, no seeders, Swagger/OpenAPI and H2 console off,
  no SQL logging, generic error bodies without stack traces or exception details.
- Startup fails when DB settings are missing, the DB URL is not PostgreSQL with TLS, `JWT_SECRET` is weak or
  missing, or CORS is empty / wildcard / non-https; `prod` cannot be combined with `dev`/`test`.
- `POST /auth/login` (10 per minute) and `POST /auth/register` (5 per hour) are rate-limited per client IP;
  excess requests get `429` with `Retry-After`. The limiter keeps at most 10,000 clients in memory and only
  trusts the `X-Forwarded-For` entry added by Render's proxy (`RATE_LIMIT_TRUSTED_PROXIES=1`). Limits are
  per instance (in memory) and reset on restart.
- The container runs as a non-root user with a JRE-only image; `.dockerignore` keeps `.env`, keys, local
  databases, tests and the frontend out of the build.

### Troubleshooting

- **First request takes 30–60 s:** Render free services sleep after ~15 minutes without traffic and cold-start
  on the next request (JVM start + Spring Boot); Neon may also resume from suspend. The frontend waits up to
  60 s per request; if a cold start takes longer, retry, or open `/health` first to wake the service.
- **Out of memory / restarts (512 MB):** the image limits heap to 45% of the container memory plus capped
  metaspace/code cache. If Render reports memory limit restarts, lower `-XX:MaxRAMPercentage` (e.g. 40) via
  `JAVA_TOOL_OPTIONS`; if logs show `java.lang.OutOfMemoryError: Java heap space`, raise it slightly (≤ 55).
  Keep `DB_POOL_SIZE` small.
- **`Unsafe configuration, refusing to start`:** the log lists which variables to fix.
- **Flyway `Validate failed` / Hibernate `Schema-validation: missing column`:** an applied migration was edited
  or an entity changed without a new migration – add a new `V<n>__...sql`.
- **Connection errors to Neon:** check `DB_URL` is `jdbc:postgresql://...?sslmode=require` and the
  user/password are in `DB_USERNAME` / `DB_PASSWORD`, not in the URL.
- **Browser shows CORS errors:** `CORS_ALLOWED_ORIGINS` must exactly match the frontend origin (scheme + host,
  no trailing slash); redeploy the backend after changing it.
- **Users are logged out on refresh:** by design – the JWT is kept in memory only.

---

## 🔮 Future Enhancements

- Export to PDF/Excel
- Email Notifications
- Token refresh / remember-me

---

## 👩‍💻 Author

**Archana Chelmila**

GitHub:
https://github.com/archanahuman
