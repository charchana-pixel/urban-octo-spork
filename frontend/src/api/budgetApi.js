import client from './client'

// GET /budgets -> [{ id, year, month, amount }] newest first
export async function listBudgets() {
  const { data } = await client.get('/budgets')
  return data
}

// PUT /budgets/{year}/{month} { amount } creates or updates
export async function saveBudget(year, month, amount) {
  const { data } = await client.put(`/budgets/${year}/${month}`, { amount: Number(amount) })
  return data
}

export async function deleteBudget(year, month) {
  await client.delete(`/budgets/${year}/${month}`)
}
