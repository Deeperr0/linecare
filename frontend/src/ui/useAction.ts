import { useRef, useState } from 'react'

/** Runs something after a click: one at a time, with a visible error if it fails. */
export function useAction(action: () => Promise<void>) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const running = useRef(false)

  async function run() {
    // A ref, because a second click can come before React has disabled the button.
    if (running.current) return
    running.current = true
    setBusy(true)
    setError(null)
    try {
      await action()
    } catch (problem) {
      setError(problem instanceof Error ? problem.message : 'That did not work. Try again.')
    } finally {
      running.current = false
      setBusy(false)
    }
  }
  return { run, busy, error }
}
