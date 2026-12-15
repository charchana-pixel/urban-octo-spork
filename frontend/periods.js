import { monthName } from './format'

export const MONTH_OPTIONS = Array.from({ length: 12 }, (_, i) => ({
  value: i + 1,
  label: monthName(i + 1),
}))

/** Years from `back` before to `ahead` after the reference year (inclusive). */
export function yearOptions(around = new Date().getFullYear(), back = 5, ahead = 1) {
  return Array.from({ length: back + ahead + 1 }, (_, i) => {
    const year = around - back + i
    return { value: year, label: String(year) }
  })
}

export function currentPeriod() {
  const now = new Date()
  return { year: now.getFullYear(), month: now.getMonth() + 1 }
}
