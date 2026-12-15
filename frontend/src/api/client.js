import axios from 'axios'

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'

// The access token lives only in memory (never localStorage/sessionStorage).
let accessToken = null
let unauthorizedHandler = null

export function setAccessToken(token) {
  accessToken = token
}

/** Called when an authenticated request is rejected with 401 (expired/invalid token). */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

const client = axios.create({
  baseURL,
  timeout: 60000, // a sleeping Render free instance needs up to about a minute to cold-start
  headers: { Accept: 'application/json' },
})

client.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  return config
})

client.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    const url = error.config?.url ?? ''
    // A 401 from /auth/* means bad credentials, not an expired session.
    if (status === 401 && accessToken && !url.startsWith('/auth/') && unauthorizedHandler) {
      unauthorizedHandler()
    }
    return Promise.reject(error)
  },
)

export default client
