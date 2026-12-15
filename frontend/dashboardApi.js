import client from './client'

// GET /dashboard/summary?year&month
export async function getSummary(year, month) {
  const { data } = await client.get('/dashboard/summary', { params: { year, month } })
  return data
}

// GET /dashboard/history?months  (oldest first, includes empty months)
export async function getHistory(months = 6) {
  const { data } = await client.get('/dashboard/history', { params: { months } })
  return data
}
