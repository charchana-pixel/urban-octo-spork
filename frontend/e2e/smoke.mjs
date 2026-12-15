/**
 * FinTrack browser smoke test (Playwright driving an installed Chromium-based browser).
 *
 * Prerequisites: backend running with the `dev` profile (demo users seeded) and the frontend dev server running.
 *   npm run test:e2e
 *
 * Environment (all optional):
 *   E2E_BASE_URL   frontend URL           (default http://localhost:5173)
 *   E2E_API_URL    backend URL            (default http://localhost:8080)
 *   E2E_BROWSER    msedge | chrome | chromium (default msedge)
 *   E2E_HEADED     set to 1 to watch the run
 *   E2E_ALICE_PASSWORD / E2E_BOB_PASSWORD  demo passwords (dev-profile defaults are in the root README)
 *
 * The test uses a dedicated throwaway user ("smoke_user", created on first run) with a deterministic dataset,
 * and removes the records it creates. It never modifies the seeded demo users' data.
 */
import { chromium } from 'playwright-core'

const BASE = process.env.E2E_BASE_URL ?? 'http://localhost:5173'
const API = process.env.E2E_API_URL ?? 'http://localhost:8080'
const BROWSER = process.env.E2E_BROWSER ?? 'msedge'
const SMOKE = { username: 'smoke_user', password: process.env.E2E_SMOKE_PASSWORD ?? 'Smoke#Test2026' }
const ALICE = { username: 'demo_alice', password: process.env.E2E_ALICE_PASSWORD ?? 'DemoAlice#2026' }
const BOB = { username: 'demo_bob', password: process.env.E2E_BOB_PASSWORD ?? 'DemoBob#2026' }

const results = []
async function check(name, fn) {
  try {
    await fn()
    results.push({ ok: true, name })
  } catch (error) {
    results.push({ ok: false, name, detail: String(error.message).split('\n')[0] })
  }
}

const pad = (n) => String(n).padStart(2, '0')
const now = new Date()
const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
const budgetYear = now.getFullYear() + 1 // a future month keeps budget CRUD clear of any seeded data
const stamp = String(Date.now()).slice(-6)
const T = { expense: `Smoke Groceries ${stamp}`, expenseEdited: `Smoke Groceries Edited ${stamp}`, expense2: `Smoke Fuel ${stamp}`, income: `Smoke Salary ${stamp}` }

// ---------- API helpers (setup, cleanup and independent assertions) ----------
async function apiToken({ username, password }, { registerIfMissing = false } = {}) {
  const call = (path) =>
    fetch(API + path, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username, password }) })
  let response = await call('/auth/login')
  if (response.status === 401 && registerIfMissing) {
    await call('/auth/register')
    response = await call('/auth/login')
  }
  if (!response.ok) throw new Error(`API login failed for ${username} (${response.status})`)
  const body = await response.json()
  return body.token ?? body.accessToken ?? body.jwt
}

async function purgeSmokeData(token) {
  const headers = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }
  for (const path of ['/expenses', '/incomes']) {
    const page = await (await fetch(`${API}${path}?page=0&size=100&sortBy=date&direction=desc`, { headers })).json()
    for (const row of page.content ?? []) await fetch(`${API}${path}/${row.id}`, { method: 'DELETE', headers })
  }
  const budgets = await (await fetch(`${API}/budgets`, { headers })).json()
  for (const b of budgets) await fetch(`${API}/budgets/${b.year}/${b.month}`, { method: 'DELETE', headers })
}

// ---------- UI helpers ----------
let page
async function signIn({ username, password }) {
  await page.goto(`${BASE}/login`)
  await page.getByLabel('Username').fill(username)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByRole('button', { name: 'Log out' }).waitFor({ timeout: 10000 })
  await page.getByRole('link', { name: 'Dashboard' }).first().click()
  await page.getByRole('heading', { name: 'Dashboard', level: 1 }).waitFor()
}
async function signOut() {
  await page.getByRole('button', { name: 'Log out' }).click()
  await page.waitForURL('**/login')
}
const goTo = async (linkName, heading) => {
  await page.getByRole('link', { name: linkName, exact: true }).first().click()
  await page.getByRole('heading', { name: heading, level: 1 }).waitFor()
}
async function fillTransaction(values, submitName) {
  const dialog = page.locator('dialog')
  await dialog.getByLabel('Title').fill(values.title)
  if (values.category) await dialog.getByLabel('Category').selectOption(values.category)
  await dialog.getByLabel('Amount (₹)').fill(values.amount)
  await dialog.getByLabel('Date').fill(today)
  await dialog.getByRole('button', { name: submitName }).click()
}
const cards = () => page.locator('section[aria-label="Monthly totals"]')
const rowWith = (text) => page.locator('table tbody tr', { hasText: text })

// ---------- run ----------
const browser = await chromium.launch({ channel: BROWSER === 'chromium' ? undefined : BROWSER, headless: process.env.E2E_HEADED !== '1' })
const context = await browser.newContext({ viewport: { width: 1280, height: 900 } })
page = await context.newPage()
const consoleErrors = []
page.on('pageerror', (e) => consoleErrors.push(`pageerror: ${e.message.slice(0, 160)}`))
page.on('console', (m) => {
  // 401 (bad login) and 409 (duplicate username) are triggered deliberately below
  if (m.type() === 'error' && !/status of (401|409)/.test(m.text())) consoleErrors.push(m.text().slice(0, 160))
})

let smokeToken
try {
  smokeToken = await apiToken(SMOKE, { registerIfMissing: true })
  await purgeSmokeData(smokeToken)

  // ---- Authentication ----
  await check('auth: protected route redirects to /login', async () => {
    await page.goto(`${BASE}/expenses`)
    await page.waitForURL('**/login')
  })
  await check('auth: empty form shows validation', async () => {
    await page.getByRole('button', { name: 'Sign in' }).click()
    await page.getByText(/required/i).first().waitFor({ timeout: 3000 })
  })
  await check('auth: wrong password shows backend error', async () => {
    await page.getByLabel('Username').fill(SMOKE.username)
    await page.getByLabel('Password').fill('Wrong#Pass123')
    await page.getByRole('button', { name: 'Sign in' }).click()
    await page.getByRole('alert').first().waitFor({ timeout: 5000 })
    if (!page.url().endsWith('/login')) throw new Error('left the login page')
  })
  await check('auth: valid login reaches the dashboard', async () => {
    await signIn(SMOKE)
  })
  await check('auth: duplicate registration is rejected with a message', async () => {
    await signOut()
    await page.goto(`${BASE}/register`)
    await page.getByLabel('Username').fill(SMOKE.username)
    await page.getByLabel('Password', { exact: true }).fill(SMOKE.password)
    await page.getByLabel('Confirm password').fill(SMOKE.password)
    await page.getByRole('button', { name: 'Create account' }).click()
    await page.getByRole('alert').first().waitFor({ timeout: 5000 })
    await signIn(SMOKE)
  })

  // ---- Empty state for a clean user ----
  await check('dashboard: clean user sees empty states and "Not set" budget', async () => {
    await page.getByText('No expenses this month').waitFor({ timeout: 5000 })
    await page.getByText('No budget is set for').waitFor()
  })

  // ---- Income CRUD ----
  await check('income: create', async () => {
    await goTo('Income', 'Income')
    await page.getByRole('button', { name: 'Add income' }).first().click()
    await fillTransaction({ title: T.income, category: 'SALARY', amount: '50000' }, 'Add income')
    await rowWith(T.income).waitFor({ timeout: 5000 })
  })
  await check('income: validation rejects a negative amount', async () => {
    await page.getByRole('button', { name: 'Add income' }).first().click()
    await fillTransaction({ title: 'x', amount: '-5' }, 'Add income')
    await page.locator('dialog').getByText(/valid|greater|positive/i).first().waitFor({ timeout: 3000 })
    await page.locator('dialog').getByRole('button', { name: 'Cancel' }).click()
  })
  await check('income: edit', async () => {
    await page.getByRole('button', { name: `Edit ${T.income}`, exact: true }).click()
    await page.locator('dialog').getByLabel('Amount (₹)').fill('52000')
    await page.locator('dialog').getByRole('button', { name: 'Save changes' }).click()
    await page.waitForFunction((t) => [...document.querySelectorAll('table tbody tr')].some((r) => r.innerText.includes(t) && r.innerText.includes('52,000.00')), T.income, { timeout: 5000 })
    // restore a round figure for the dashboard maths below
    await page.getByRole('button', { name: `Edit ${T.income}`, exact: true }).click()
    await page.locator('dialog').getByLabel('Amount (₹)').fill('50000')
    await page.locator('dialog').getByRole('button', { name: 'Save changes' }).click()
    await page.waitForFunction((t) => [...document.querySelectorAll('table tbody tr')].some((r) => r.innerText.includes(t) && r.innerText.includes('50,000.00')), T.income, { timeout: 5000 })
  })
  await check('income: delete requires confirmation', async () => {
    await page.getByRole('button', { name: 'Add income' }).first().click()
    await fillTransaction({ title: `Smoke Temp ${stamp}`, amount: '10' }, 'Add income')
    await rowWith(`Smoke Temp ${stamp}`).waitFor({ timeout: 5000 })
    await page.getByRole('button', { name: `Delete Smoke Temp ${stamp}` }).click()
    await page.getByRole('button', { name: 'Cancel' }).click()
    await rowWith(`Smoke Temp ${stamp}`).waitFor()
    await page.getByRole('button', { name: `Delete Smoke Temp ${stamp}` }).click()
    await page.locator('dialog').getByRole('button', { name: 'Delete' }).click()
    await rowWith(`Smoke Temp ${stamp}`).waitFor({ state: 'detached', timeout: 5000 })
  })

  // ---- Expense CRUD and filters ----
  await check('expenses: create two expenses', async () => {
    await goTo('Expenses', 'Expenses')
    await page.getByRole('button', { name: 'Add expense' }).first().click()
    await page.getByRole('button', { name: 'Add expense' }).last().click() // empty submit
    await page.locator('dialog').getByText(/required/i).first().waitFor({ timeout: 3000 })
    await fillTransaction({ title: T.expense, category: 'FOOD', amount: '1000' }, 'Add expense')
    await rowWith(T.expense).waitFor({ timeout: 5000 })
    await page.getByRole('button', { name: 'Add expense' }).first().click()
    await fillTransaction({ title: T.expense2, category: 'TRANSPORT', amount: '250.50' }, 'Add expense')
    await rowWith(T.expense2).waitFor({ timeout: 5000 })
  })
  await check('expenses: edit sends the id and updates the row', async () => {
    await page.getByRole('button', { name: `Edit ${T.expense}`, exact: true }).click()
    await page.locator('dialog').getByLabel('Title').fill(T.expenseEdited)
    await page.locator('dialog').getByRole('button', { name: 'Save changes' }).click()
    await rowWith(T.expenseEdited).waitFor({ timeout: 5000 })
  })
  await check('expenses: category, title and amount filters', async () => {
    await page.getByLabel('Filter by').selectOption('category')
    await page.getByLabel('Category', { exact: true }).selectOption('TRANSPORT')
    await page.getByRole('button', { name: 'Apply' }).click()
    await rowWith(T.expense2).waitFor({ timeout: 5000 })
    await rowWith(T.expenseEdited).waitFor({ state: 'detached', timeout: 5000 }) // only the filtered rows remain
    await page.getByLabel('Filter by').selectOption('title')
    await page.getByLabel('Title contains').fill(stamp)
    await page.getByRole('button', { name: 'Apply' }).click()
    await rowWith(T.expenseEdited).waitFor({ timeout: 5000 })
    await page.getByLabel('Filter by').selectOption('amountLess')
    await page.getByLabel(/Amount below/).fill('1')
    await page.getByRole('button', { name: 'Apply' }).click()
    await page.getByText('No expenses match this filter').waitFor({ timeout: 5000 })
  })
  await check('expenses: unsafe title filter is rejected client-side', async () => {
    await page.getByLabel('Filter by').selectOption('title')
    await page.getByLabel('Title contains').fill('a/b')
    await page.getByRole('button', { name: 'Apply' }).click()
    await page.locator('form').getByText(/not|invalid|cannot|character/i).first().waitFor({ timeout: 3000 })
    await page.getByRole('button', { name: 'Clear' }).click()
  })
  await check('expenses: delete requires confirmation', async () => {
    await page.getByRole('button', { name: `Delete ${T.expense2}` }).click()
    await page.getByRole('button', { name: 'Cancel' }).click()
    await rowWith(T.expense2).waitFor()
    await page.getByRole('button', { name: `Delete ${T.expense2}` }).click()
    await page.locator('dialog').getByRole('button', { name: 'Delete' }).click()
    await rowWith(T.expense2).waitFor({ state: 'detached', timeout: 5000 })
    // re-add so the dashboard maths below is deterministic (1000 + 250.50)
    await page.getByRole('button', { name: 'Add expense' }).first().click()
    await fillTransaction({ title: T.expense2, category: 'TRANSPORT', amount: '250.50' }, 'Add expense')
    await rowWith(T.expense2).waitFor({ timeout: 5000 })
  })

  // ---- Budget CRUD (future month) ----
  await check('budgets: create, update and delete a budget', async () => {
    await goTo('Budgets', 'Budgets')
    await page.getByLabel('Year', { exact: true }).selectOption(String(budgetYear))
    await page.getByLabel('Month', { exact: true }).selectOption('1')
    await page.getByText(`Budget for January ${budgetYear}`).waitFor()
    await page.getByRole('button', { name: 'Set budget' }).first().click()
    await page.locator('dialog').getByLabel('Budget amount (₹)').fill('3000')
    await page.locator('dialog').getByRole('button', { name: 'Save budget' }).click()
    await page.getByText('₹3,000.00').first().waitFor({ timeout: 5000 })
    await page.getByRole('button', { name: 'Update budget' }).click()
    await page.locator('dialog').getByLabel('Budget amount (₹)').fill('5000')
    await page.locator('dialog').getByRole('button', { name: 'Save budget' }).click()
    await page.getByText('₹5,000.00').first().waitFor({ timeout: 5000 })
    await page.getByRole('button', { name: 'Delete', exact: true }).first().click()
    await page.locator('dialog').getByRole('button', { name: 'Delete' }).click()
    await page.getByText('No budget is set for').waitFor({ timeout: 5000 })
  })

  // ---- Dashboard calculations: income 50,000, expenses 1,250.50, budget 2,000 ----
  await check('dashboard: totals, balance, remaining budget and utilization are correct', async () => {
    await goTo('Budgets', 'Budgets')
    await page.getByLabel('Year', { exact: true }).selectOption(String(now.getFullYear())) // the page keeps its last period
    await page.getByLabel('Month', { exact: true }).selectOption(String(now.getMonth() + 1))
    await page.getByRole('button', { name: 'Set budget' }).first().click()
    await page.locator('dialog').getByLabel('Budget amount (₹)').fill('2000')
    await page.locator('dialog').getByRole('button', { name: 'Save budget' }).click()
    await page.getByText('Within budget').first().waitFor({ timeout: 5000 })
    await goTo('Dashboard', 'Dashboard')
    const totals = cards()
    await totals.getByText('₹50,000.00').waitFor({ timeout: 5000 })
    await totals.getByText('₹1,250.50').waitFor()
    await totals.getByText('₹48,749.50').waitFor() // balance = income - expenses
    await totals.getByText('Remaining: ₹749.50').waitFor() // budget - expenses
    await page.getByText('62.5% used').waitFor() // 1250.50 / 2000
    await page.getByText('Within budget').first().waitFor()
  })
  await check('dashboard: crossing 80% shows the approaching-limit warning, over 100% shows exceeded', async () => {
    await goTo('Expenses', 'Expenses')
    await page.getByRole('button', { name: 'Add expense' }).first().click()
    await fillTransaction({ title: `Smoke Extra ${stamp}`, category: 'OTHERS', amount: '500' }, 'Add expense') // 1750.50 = 87.5%
    await rowWith(`Smoke Extra ${stamp}`).waitFor({ timeout: 5000 })
    await goTo('Dashboard', 'Dashboard')
    await page.getByText('87.5% used').waitFor({ timeout: 5000 })
    await page.getByText(/approaching the limit/i).waitFor()
    await goTo('Expenses', 'Expenses')
    await page.getByRole('button', { name: 'Add expense' }).first().click()
    await fillTransaction({ title: `Smoke Over ${stamp}`, category: 'OTHERS', amount: '500' }, 'Add expense') // 2250.50
    await rowWith(`Smoke Over ${stamp}`).waitFor({ timeout: 5000 })
    await goTo('Dashboard', 'Dashboard')
    await page.getByText(/budget is exceeded by ₹250\.50/i).waitFor({ timeout: 5000 })
    await cards().getByText('₹47,749.50').waitFor() // 50000 - 2250.50
  })
  await check('dashboard: values match the backend summary API', async () => {
    const response = await fetch(`${API}/dashboard/summary?year=${now.getFullYear()}&month=${now.getMonth() + 1}`, {
      headers: { Authorization: `Bearer ${smokeToken}` },
    })
    const s = await response.json()
    const ok = Number(s.totalIncome) === 50000 && Number(s.totalExpenses) === 2250.5 && Number(s.remainingBalance) === 47749.5 &&
      Number(s.remainingBudget) === -250.5 && s.budgetStatus === 'EXCEEDED'
    if (!ok) throw new Error('summary API values differ from expected')
  })
  await check('reports: renders totals, charts and monthly table', async () => {
    await goTo('Reports', 'Reports')
    await page.getByText('Net balance trend').waitFor({ timeout: 8000 })
    await page.getByText('Monthly breakdown').waitFor()
  })

  // ---- Cross-user isolation ----
  await check('isolation: other users never see this user\'s records', async () => {
    for (const user of [ALICE, BOB]) {
      await signOut()
      await signIn(user)
      await goTo('Expenses', 'Expenses')
      await page.locator('table tbody tr').first().waitFor({ timeout: 5000 })
      await page.getByLabel('Filter by').selectOption('title')
      await page.getByLabel('Title contains').fill(stamp)
      await page.getByRole('button', { name: 'Apply' }).click()
      await page.getByText('No expenses match this filter').waitFor({ timeout: 5000 })
      await goTo('Income', 'Income')
      await page.locator('table tbody tr').first().waitFor({ timeout: 5000 })
      if ((await page.locator('main').innerText()).includes(stamp)) throw new Error(`${user.username} can see smoke income`)
    }
    // direct API access with another user's token must not return foreign rows
    const bobToken = await apiToken(BOB)
    const list = await (await fetch(`${API}/expenses?page=0&size=100`, { headers: { Authorization: `Bearer ${bobToken}` } })).json()
    if ((list.content ?? []).some((r) => String(r.title).includes(stamp))) throw new Error('API leaked a foreign expense')
  })
  await check('session: refresh drops the in-memory token', async () => {
    await page.reload()
    await page.waitForURL('**/login', { timeout: 5000 })
  })

  // ---- Responsive ----
  await check('mobile: navigation drawer works and nothing overflows horizontally', async () => {
    const mobile = await browser.newContext({ viewport: { width: 390, height: 800 } })
    const p = await mobile.newPage()
    await p.goto(`${BASE}/login`)
    await p.getByLabel('Username').fill(ALICE.username)
    await p.getByLabel('Password').fill(ALICE.password)
    await p.getByRole('button', { name: 'Sign in' }).click()
    await p.getByRole('button', { name: 'Open navigation menu' }).waitFor({ timeout: 10000 })
    await p.getByRole('button', { name: 'Open navigation menu' }).click()
    await p.getByRole('link', { name: 'Expenses' }).click()
    await p.getByRole('heading', { name: 'Expenses', level: 1 }).waitFor()
    await p.locator('main ul li').first().waitFor({ timeout: 5000 })
    if (await p.evaluate(() => document.documentElement.scrollWidth > window.innerWidth + 1)) throw new Error('horizontal overflow')
    await mobile.close()
  })

  await check('browser console has no unexpected errors', async () => {
    if (consoleErrors.length) throw new Error(consoleErrors.join(' | '))
  })
} finally {
  try {
    await purgeSmokeData(smokeToken ?? (await apiToken(SMOKE)))
  } catch {
    console.warn('warning: smoke data cleanup failed')
  }
  await browser.close()
}

for (const r of results) console.log(`${r.ok ? 'PASS' : 'FAIL'}  ${r.name}${r.ok ? '' : `  :: ${r.detail}`}`)
const failed = results.filter((r) => !r.ok).length
console.log(`\n${results.length - failed}/${results.length} checks passed`)
process.exit(failed ? 1 : 0)

