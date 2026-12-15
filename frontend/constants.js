// Categories offered in the UI. The backend accepts any category text (normalized to upper case);
// these are the standard ones used across the app.
export const EXPENSE_CATEGORIES = [
  'FOOD', 'SHOPPING', 'TRANSPORT', 'RENT', 'ENTERTAINMENT', 'HEALTHCARE', 'UTILITIES', 'OTHERS',
]

export const INCOME_CATEGORIES = [
  'SALARY', 'FREELANCE', 'BONUS', 'BUSINESS', 'INVESTMENT', 'OTHERS',
]

// Sort fields allowed by GET /expenses and GET /incomes
export const SORT_FIELDS = [
  { value: 'date', label: 'Date' },
  { value: 'amount', label: 'Amount' },
  { value: 'title', label: 'Title' },
  { value: 'category', label: 'Category' },
]

export const PAGE_SIZE = 10

export const BUDGET_STATUS = {
  NOT_SET: { label: 'Not set', tone: 'slate' },
  WITHIN_BUDGET: { label: 'Within budget', tone: 'emerald' },
  APPROACHING_LIMIT: { label: 'Approaching limit', tone: 'amber' },
  LIMIT_REACHED: { label: 'Limit reached', tone: 'orange' },
  EXCEEDED: { label: 'Exceeded', tone: 'red' },
}

// Chart palette (emerald-led, distinguishable)
export const CHART_COLORS = [
  '#059669', '#0ea5e9', '#f59e0b', '#8b5cf6', '#ef4444', '#14b8a6', '#ec4899', '#64748b',
]
