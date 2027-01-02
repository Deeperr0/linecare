import { Play, Square } from 'lucide-react'
import { useEffect, useState } from 'react'
import { ApiError, call, type DemoState } from '../api'
import { lineName } from '../catalog'
import { formatTime } from '../format'

const EVERY = 4_000

/** The invented machine only moves while this page asks it to. */
export function DemoLine({ onChange }: { onChange: () => void }) {
  const [on, setOn] = useState(false)
  const [state, setState] = useState<DemoState | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!on) return
    let active = true
    let last = ''
    let timer: ReturnType<typeof setTimeout>
    async function tick() {
      try {
        const answer = await call<DemoState>('POST', '/api/demo-line/ticks')
        if (active) {
          setState(answer)
          if (answer.since !== last) onChange()
          last = answer.since
          setError(null)
        }
      } catch (problem) {
        if (active) setError(problem instanceof ApiError ? problem.message : 'The demo line did not answer.')
      }
      // The next tick is planned after the answer, so slow answers don't pile up.
      if (active) timer = setTimeout(() => void tick(), EVERY)
    }
    void tick()
    return () => {
      active = false
      clearTimeout(timer)
    }
  }, [on, onChange])

  return (
    <section className="demo" aria-label="Demo line">
      <button onClick={() => setOn(!on)}>
        {on ? <Square aria-hidden size={16} /> : <Play aria-hidden size={16} />}
        <span className="long">{on ? 'Pause the demo line' : 'Start the demo line'}</span>
        <span className="short" aria-hidden>Demo</span>
      </button>
      <p role="status">
        {error ? error
          : !on ? 'Invented machine signals. They run while this page is open.'
          : !state ? 'Starting'
          : `${lineName(state.line)} ${state.stopped ? 'stopped at' : 'runs since'} ${formatTime(state.since)}`}
      </p>
    </section>
  )
}
