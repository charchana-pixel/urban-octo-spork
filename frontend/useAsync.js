import { useCallback, useEffect, useState } from 'react'
import { getErrorMessage } from '../utils/errors'

/**
 * Runs `load` (a stable, memoized async function) and tracks loading/error state.
 * Previous data stays visible while reloading. Returns { data, loading, error, reload }.
 */
export function useAsync(load) {
  const [state, setState] = useState({ data: null, error: null, loading: true })
  const [tick, setTick] = useState(0)

  useEffect(() => {
    let cancelled = false
    setState((s) => ({ ...s, loading: true, error: null }))

    load()
      .then((data) => {
        if (!cancelled) setState({ data, error: null, loading: false })
      })
      .catch((err) => {
        if (!cancelled) setState((s) => ({ ...s, error: getErrorMessage(err), loading: false }))
      })

    return () => {
      cancelled = true
    }
  }, [load, tick])

  const reload = useCallback(() => setTick((t) => t + 1), [])

  return { ...state, reload }
}
