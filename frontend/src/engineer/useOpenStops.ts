import { useEffect, useState } from 'react'
import { call, type OpenStop } from '../api'

const EVERY = 5_000

/**
 * Lines that stand still right now. Undefined while loading, null if the server can't be
 * reached. A new `refresh` number asks again at once.
 */
export function useOpenStops(refresh: number): OpenStop[] | null | undefined {
  const [open, setOpen] = useState<OpenStop[] | null>()

  useEffect(() => {
    let active = true
    async function look() {
      if (document.visibilityState !== 'visible') return
      const answer = await call<OpenStop[]>('GET', '/api/lines/open-stops').catch(() => null)
      if (active) setOpen(answer)
    }
    void look()
    const timer = setInterval(() => void look(), EVERY)
    return () => {
      active = false
      clearInterval(timer)
    }
  }, [refresh])

  return open
}
