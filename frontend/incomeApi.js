import client from './client'
import { adaptPage, toTransactionPayload } from './adapters'

// GET /incomes?page&size&sortBy&direction&year&month (month requires year)
export async function listIncomes({ page, size, sortBy, direction, year, month }) {
  const params = { page, size, sortBy, direction }
  if (year) params.year = year
  if (year && month) params.month = month
  const { data } = await client.get('/incomes', { params })
  return adaptPage(data)
}

export async function createIncome(values) {
  const { data } = await client.post('/incomes', toTransactionPayload(values))
  return data
}

// PUT /incomes/{id}
export async function updateIncome(id, values) {
  const { data } = await client.put(`/incomes/${id}`, toTransactionPayload(values))
  return data
}

export async function deleteIncome(id) {
  await client.delete(`/incomes/${id}`)
}
