import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError, call } from '../api'

export type Loaded<T> = { data?: T | undefined; error?: ApiError | undefined; loading: boolean; reload: () => Promise<void> }

/**
 * Loads something and keeps the last answer on screen while a newer one is on its way, or
 * if loading fails. `error` and `data` can therefore both be there.
 */
export function useApi<T>(path: string) {
  const [state, setState] = useState<{ path: string; data?: T; error?: ApiError }>({ path })
  const [loading, setLoading] = useState(true)
  const newest = useRef(0)

  const reload = useCallback(async () => {
    const run = ++newest.current
    setLoading(true)
    try {
      const data = await call<T>('GET', path)
      if (run === newest.current) setState({ path, data })
    } catch (error) {
      if (run === newest.current) {
        const shown = error instanceof ApiError ? error : new ApiError('This could not be loaded. Try again.', null)
        setState((before) => (before.path === path ? { ...before, error: shown } : { path, error: shown }))
      }
    } finally {
      if (run === newest.current) setLoading(false)
    }
  }, [path])

  useEffect(() => {
    void reload()
    return () => void newest.current++
  }, [reload])

  return { data: state.data, error: state.error, loading, reload }
}
