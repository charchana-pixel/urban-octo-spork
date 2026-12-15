import { toISODate } from './format'

const AMOUNT_PATTERN = /^\d{1,10}(\.\d{1,2})?$/

export function validateAmount(value) {
  const text = String(value ?? '').trim()
  if (!text) return 'Amount is required'
  if (!AMOUNT_PATTERN.test(text)) return 'Enter a valid amount (up to 2 decimal places)'
  if (Number(text) <= 0) return 'Amount must be greater than zero'
  return null
}

export function validateDate(value, { allowFuture = false } = {}) {
  if (!value) return 'Date is required'
  if (!allowFuture && value > toISODate()) return 'Date cannot be in the future'
  return null
}

/** Shared by expense and income forms. Returns {} when valid. */
export function validateTransaction({ title, category, amount, date }) {
  const errors = {}
  if (!title?.trim()) errors.title = 'Title is required'
  else if (title.trim().length > 100) errors.title = 'Title must be at most 100 characters'

  if (!category?.trim()) errors.category = 'Category is required'
  else if (category.trim().length > 50) errors.category = 'Category must be at most 50 characters'

  const amountError = validateAmount(amount)
  if (amountError) errors.amount = amountError

  const dateError = validateDate(date)
  if (dateError) errors.date = dateError

  return errors
}

export function validateCredentials({ username, password }, { strict }) {
  const errors = {}
  if (!username?.trim()) errors.username = 'Username is required'
  if (!password) errors.password = 'Password is required'

  if (strict) {
    const u = username?.trim() ?? ''
    if (u && (u.length < 3 || u.length > 50)) errors.username = 'Username must be 3 to 50 characters'
    else if (u && !/^[A-Za-z0-9._-]+$/.test(u)) {
      errors.username = "Use only letters, digits, '.', '_' and '-'"
    }
    if (password) {
      if (password.length < 8 || password.length > 72) errors.password = 'Password must be 8 to 72 characters'
      else if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) {
        errors.password = 'Password must contain at least one letter and one digit'
      }
    }
  }
  return errors
}

// Characters that cannot be safely sent inside a URL path segment to the backend.
export function validatePathText(value, label) {
  const text = value?.trim() ?? ''
  if (!text) return `${label} is required`
  if (/[\\/%;?#]/.test(text)) return `${label} cannot contain / \\ % ; ? #`
  return null
}
