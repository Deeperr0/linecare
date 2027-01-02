import { ArrowDown, ArrowUp } from 'lucide-react'
import { formatMinutes } from '../format'

/** Compared with the week before. Less lost time is good, so down is green. */
export function Change({ now, before }: { now: number; before: number }) {
  if (now === before) return <span className="change">No change</span>
  const more = now > before
  const Icon = more ? ArrowUp : ArrowDown
  return <span className={more ? 'change worse' : 'change better'}><Icon aria-hidden size={14} />{formatMinutes(Math.abs(now - before))}<span className="sr-only">{more ? ' more' : ' less'} than the week before</span></span>
}

/** A tiny chart for a table row. The numbers are in the row's details. */
export function Spark({ values }: { values: number[] }) {
  const most = Math.max(1, ...values)
  return (
    <svg className="spark" viewBox={`0 0 ${values.length * 6} 24`} aria-hidden>
      {values.map((value, index) => {
        const height = Math.max(1, (value / most) * 24)
        return <rect key={index} x={index * 6} y={24 - height} width="4" height={height} rx="1" />
      })}
    </svg>
  )
}
