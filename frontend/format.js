// Centralized currency and date formatting (INR, Indian numbering system).

const inr = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})

const inrCompact = new Intl.NumberFormat('en-IN', {
  notation: 'compact',
  maximumFractionDigits: 1,
})

const MONTH_NAMES = [
  'January', 'February', 'March', 'April', 'May', 'June',
  'July', 'August', 'September', 'October', 'November', 'December',
]

export function formatINR(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '—'
  return inr.format(Number(value))
}

/** Short form for chart axes, e.g. ₹1.2L. */
export function formatCompactINR(value) {
  return `₹${inrCompact.format(Number(value) || 0)}`
}

export function formatPercent(value) {
  if (value === null || value === undefined) return '—'
  const number = Number(value)
  if (number > 999) return '>999%' // keep extreme over-budget values readable
  return `${number.toFixed(1)}%`
}

export function monthName(month) {
  return MONTH_NAMES[month - 1] ?? ''
}

export function shortMonthName(month) {
  return monthName(month).slice(0, 3)
}

export function formatMonthYear(year, month) {
  return `${monthName(month)} ${year}`
}

/** Parses "yyyy-MM-dd" without timezone shifts. */
function parseISODate(iso) {
  const [y, m, d] = String(iso).split('-').map(Number)
  return new Date(y, m - 1, d)
}

export function formatDate(iso) {
  if (!iso) return '—'
  return parseISODate(iso).toLocaleDateString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  })
}

/** Local-date "yyyy-MM-dd" (not UTC) for API payloads and <input type="date">. */
export function toISODate(date = new Date()) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

export function titleCase(text) {
  if (!text) return ''
  return text.charAt(0).toUpperCase() + text.slice(1).toLowerCase()
}
