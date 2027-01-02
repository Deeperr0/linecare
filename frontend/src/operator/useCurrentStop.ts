import { useEffect, useState } from 'react'
import { call, type CurrentStop } from '../api'
import type { Line } from '../catalog'

const EVERY = 5_000

/** What the machine reports for this line. Null if nothing is known, for example offline. */
export function useCurrentStop(line: Line): CurrentStop | null {
  const [current, setCurrent] = useState<CurrentStop | null>(null)

  useEffect(() => {
    let active = true
    setCurrent(null)
    async function look() {
      if (document.visibilityState !== 'visible') return
      // Without an answer the operator just records the stop by hand.
      const answer = await call<CurrentStop>('GET', `/api/lines/${line}/current-stop`).catch(() => null)
      if (active) setCurrent(answer)
    }
    void look()
    const timer = setInterval(() => void look(), EVERY)
    return () => {
      active = false
      clearInterval(timer)
    }
  }, [line])

  return current
}
