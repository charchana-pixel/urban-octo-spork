import client from './client'
import { adaptPage, toTransactionPayload } from './adapters'

const enc = encodeURIComponent

// GET /expenses?page&size&sortBy&direction -> Spring page (server-side paging and sorting)
export async function listExpenses({ page, size, sortBy, direction }) {
  const { data } = await client.get('/expenses', { params: { page, size, sortBy, direction } })
  return adaptPage(data)
}

/**
 * Filter endpoints. Each returns the FULL matching list (no paging) and only one
 * filter can be applied at a time, except category + minimum amount.
 */
const FILTERS = {
  category: ({ category }) => `/expenses/category/${enc(category)}`,
  title: ({ title }) => `/expenses/titleContaining/${enc(title)}`,
  dateRange: ({ from, to }) => `/expenses/dateBetween/${from}/${to}`,
  amountGreater: ({ amount }) => `/expenses/amountGreaterThan/${amount}`,
  amountLess: ({ amount }) => `/expenses/amountLessThan/${amount}`,
  categoryAmount: ({ category, amount }) =>
    `/expenses/category/${enc(category)}/amountGreaterThan/${amount}`,
}

export async function filterExpenses(mode, params) {
  const { data } = await client.get(FILTERS[mode](params))
  return data
}

// POST /expenses -> 201 text
export async function createExpense(values) {
  await client.post('/expenses', toTransactionPayload(values))
}

// PUT /expenses: the expense id must be in the request body
export async function updateExpense(id, values) {
  await client.put('/expenses', { id, ...toTransactionPayload(values) })
}

export async function deleteExpense(id) {
  await client.delete(`/expenses/${id}`)
}
