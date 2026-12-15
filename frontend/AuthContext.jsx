import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import * as authApi from '../api/authApi'
import { setAccessToken, setUnauthorizedHandler } from '../api/client'
import { decodeJwt } from '../utils/jwt'

const AuthContext = createContext(null)

const SESSION_EXPIRED = 'Your session has expired. Please sign in again.'

/**
 * Holds the signed-in user. The JWT itself is kept in memory (api/client.js), so a page refresh
 * signs the user out: there is no refresh-token endpoint and nothing is persisted in the browser.
 */
export function AuthProvider({ children }) {
  const [session, setSession] = useState(null) // { username, expiresAt }
  const [notice, setNotice] = useState(null)

  const logout = useCallback((reason = null) => {
    setAccessToken(null)
    setSession(null)
    setNotice(typeof reason === 'string' ? reason : null)
  }, [])

  const login = useCallback(async (username, password) => {
    const token = await authApi.login(username.trim(), password)
    const claims = decodeJwt(token)
    setAccessToken(token)
    setNotice(null)
    setSession({
      username: claims.sub ?? username.trim().toLowerCase(),
      expiresAt: claims.exp ? claims.exp * 1000 : null,
    })
  }, [])

  const register = useCallback(
    (username, password) => authApi.register(username.trim(), password),
    [],
  )

  // 401 from any authenticated API call => session is over
  useEffect(() => {
    setUnauthorizedHandler(() => logout(SESSION_EXPIRED))
    return () => setUnauthorizedHandler(null)
  }, [logout])

  // Sign out automatically when the token expires
  useEffect(() => {
    if (!session?.expiresAt) return undefined
    const remaining = session.expiresAt - Date.now()
    const timer = setTimeout(() => logout(SESSION_EXPIRED), Math.max(remaining, 0))
    return () => clearTimeout(timer)
  }, [session, logout])

  const clearNotice = useCallback(() => setNotice(null), [])

  const value = useMemo(
    () => ({
      user: session,
      isAuthenticated: session !== null,
      notice,
      clearNotice,
      login,
      register,
      logout,
    }),
    [session, notice, clearNotice, login, register, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>')
  return context
}
