import type { CSSProperties, MouseEvent, PointerEvent } from 'react'
import type { TimelineStop } from '../api'
import { reasonName } from '../catalog'
import { formatMinutes, formatTime, minutesBetween } from '../format'
import { placeOnDay } from './timeline'

type Props = {
  stops: readonly TimelineStop[]
  hours: { first: number; last: number }
  /** Minutes since midnight, only if the strip shows today. */
  now?: number | undefined
  /** When the stop began that is still going on. */
  openSince?: string | undefined
  selected?: string | undefined
  onSelect?: (stop: TimelineStop) => void
}

export const describe = (stop: TimelineStop) =>
  `${reasonName(stop.reason)}, ${formatTime(stop.startedAt)} to ${formatTime(stop.endedAt)}, ${formatMinutes(minutesBetween(stop.startedAt, stop.endedAt))}`

/** One line's day. Every block is a stop. */
export function LineStrip({ stops, hours, now, openSince, selected, onSelect }: Props) {
  const total = (hours.last - hours.first) * 60
  const percent = (minute: number) => `${((minute - hours.first * 60) / total) * 100}%`
  const width = (from: number, to: number) => `${((to - from) / total) * 100}%`

  /** Short stops are hard to hit with a finger, so a tap anywhere picks the nearest one. */
  function pickNearest(event: MouseEvent<HTMLDivElement>) {
    const box = event.currentTarget.getBoundingClientRect()
    const minute = hours.first * 60 + ((event.clientX - box.left) / box.width) * total
    const distance = (stop: TimelineStop) => {
      const { start, end } = placeOnDay(stop.startedAt, stop.endedAt)
      return minute < start ? start - minute : Math.max(0, minute - end)
    }
    const nearest = stops.toSorted((a, b) => distance(a) - distance(b))[0]
    if (nearest) onSelect?.(nearest)
  }

  /** Shows the time under the mouse. Set directly, because it changes with every movement. */
  function showTime(event: PointerEvent<HTMLDivElement>) {
    const box = event.currentTarget.getBoundingClientRect()
    const part = Math.min(1, Math.max(0, (event.clientX - box.left) / box.width))
    const minute = Math.min(24 * 60 - 1, Math.round(hours.first * 60 + part * total))
    event.currentTarget.style.setProperty('--x', `${part * box.width}px`)
    const two = (value: number) => String(value).padStart(2, '0')
    event.currentTarget.querySelector<HTMLElement>('.cursor')!.dataset.time = `${two(Math.floor(minute / 60))}:${two(minute % 60)}`
  }

  const open = openSince === undefined || now === undefined ? null : minuteRange(openSince, now)
  return (
    <div className="strip" style={{ '--hours': hours.last - hours.first } as CSSProperties} onClick={onSelect && pickNearest} onPointerMove={showTime}>
      <span className="cursor" aria-hidden />
      {now !== undefined && <span className="ahead" style={{ left: percent(now) }} />}
      {stops.map((stop) => {
        const { start, end } = placeOnDay(stop.startedAt, stop.endedAt)
        const look = { className: stop.reason ? 'block' : 'block no-reason', style: { left: percent(start), width: width(start, end) } }
        if (!onSelect) return <span key={stop.id} {...look} />
        return (
          <button key={stop.id} {...look} data-tip={describe(stop)} aria-label={describe(stop)} aria-pressed={stop.id === selected}
            onClick={(event) => {
              event.stopPropagation()
              onSelect(stop)
            }} />
        )
      })}
      {open && <span className="block open" style={{ left: percent(open.start), width: width(open.start, open.end) }} />}
    </div>
  )
}

function minuteRange(since: string, now: number) {
  const { start } = placeOnDay(since, since)
  // Began yesterday: the block starts at the left edge.
  return start > now ? { start: 0, end: now } : { start, end: now }
}

export function HourMarks({ first, last }: { first: number; last: number }) {
  const hours = Array.from({ length: Math.floor((last - first) / 2) + 1 }, (_, index) => first + index * 2)
  return (
    <div className="hours" aria-hidden>
      {hours.map((hour) => <span key={hour} style={{ left: `${((hour - first) / (last - first)) * 100}%` }}>{String(hour).padStart(2, '0')}:00</span>)}
    </div>
  )
}
