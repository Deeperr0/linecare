import type { CSSProperties } from 'react'
import { formatDate, formatMinutes } from '../format'

const weekday = new Intl.DateTimeFormat('en-GB', { timeZone: 'UTC', weekday: 'short' })

type Props = { days: { day: string; minutes: number }[]; selected?: string; onSelect?: (day: string) => void }

/** Lost time per day. With `onSelect`, each column is a button that opens its day. */
export function DayColumns({ days, selected, onSelect }: Props) {
  const most = Math.max(30, ...days.map((each) => each.minutes))
  const step = most <= 90 ? 30 : most <= 240 ? 60 : 120
  const top = Math.ceil(most / step) * step
  const marks = Array.from({ length: top / step }, (_, index) => (index + 1) * step)
  return (
    <div className="day-chart">
      <div className="scale" aria-hidden>{marks.map((mark) => <span key={mark} style={{ bottom: `${(mark / top) * 100}%` }}>{formatMinutes(mark)}</span>)}</div>
    <ol className="columns">
      {days.map(({ day, minutes }, index) => {
        const lost = minutes ? formatMinutes(minutes) : 'nothing'
        const column = (
          <>
            <span className="column-space"><span className="column" style={{ height: `${(minutes / top) * 100}%`, '--i': index } as CSSProperties} /></span>
            <span aria-hidden className="column-day"><i>{weekday.format(Date.parse(day))} </i>{Number(day.slice(8))}</span>
            <span className="sr-only">{formatDate(day)}: {lost} lost</span>
          </>
        )
        return (
          <li key={day} title={`${formatDate(day)}: ${lost} lost`}>
            {onSelect ? <button aria-pressed={day === selected} onClick={() => onSelect(day)}>{column}</button> : column}
          </li>
        )
      })}
    </ol>
    </div>
  )
}
