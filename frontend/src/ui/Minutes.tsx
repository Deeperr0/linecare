import { useEffect, useRef, useState } from 'react'
import { formatMinutes } from '../format'

const duration = 450

export const calmMotion = () => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? true

/** Lost time that counts to its new value when it changes. It doesn't count up when the page opens. */
export function Minutes({ value }: { value: number }) {
  const [shown, setShown] = useState(value)
  const current = useRef(value)

  useEffect(() => {
    const from = current.current
    if (from === value) return
    const start = performance.now()
    const length = calmMotion() ? 0 : duration
    let frame = requestAnimationFrame(function step(time) {
      const part = length ? Math.min(1, Math.max(0, (time - start) / length)) : 1
      current.current = Math.round(from + (value - from) * (1 - (1 - part) ** 3))
      setShown(current.current)
      if (part < 1) frame = requestAnimationFrame(step)
    })
    return () => cancelAnimationFrame(frame)
  }, [value])

  return shown === 0 ? '0\u00a0min' : formatMinutes(shown)
}
