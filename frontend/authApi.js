import client from './client'

// POST /auth/login    { username, password } -> { token }
// POST /auth/register { username, password } -> 201 "User registered successfully."
export async function login(username, password) {
  const { data } = await client.post('/auth/login', { username, password })
  return data.token
}

export async function register(username, password) {
  await client.post('/auth/register', { username, password })
}
