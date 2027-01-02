import { ChevronLeft, ChevronRight, X } from 'lucide-react'
import { type ReactNode, useEffect, useState } from 'react'
import type { FollowUp, OpenStop, Stop, StopList, Timeline, TimelineStop } from '../api'
import { lineName, lines, type Reason, reasonName } from '../catalog'
import { count, factoryDate, formatDate, formatDay, formatElapsed, formatMinutes, formatTime, minuteOfDay } from '../format'
import { Badge } from '../ui/Badge'
import { Machine } from '../ui/Machine'
import { Minutes } from '../ui/Minutes'
import { Reveal } from '../ui/Reveal'
import { Section } from '../ui/Section'
import { type Loaded, useApi } from '../ui/useApi'
import { useNow } from '../ui/useNow'
import { Change } from './Change'
import { CorrectionDialog } from './CorrectionDialog'
import { DayColumns } from './DayColumns'
import { HourMarks, LineStrip } from './LineStrip'
import { daysBetween, hoursToShow, minutesLost, onDay, placeOnDay, splitWeeks } from './timeline'
import { useOpenStops } from './useOpenStops'

type Props = { refresh: number; canEdit: boolean; stops: Loaded<StopList>; followUps: Loaded<FollowUp[]> }

export function OverviewPage({ refresh, canEdit, stops, followUps }: Props) {
  const timeline = useApi<Timeline>('/api/timeline')
  const open = useOpenStops(refresh)

  // When a line stops or starts again, there may be a new finished stop to draw.
  const { reload } = timeline
  const key = open?.map((stop) => stop.line + stop.startedAt).join()
  useEffect(() => {
    if (key !== undefined) void reload()
  }, [key, reload])

  return (
    <Section state={timeline}>
      {(data) => <Floor timeline={data} reload={reload} open={open} canEdit={canEdit} stops={stops} followUps={followUps} />}
    </Section>
  )
}

type FloorProps = Omit<Props, 'refresh'> & { timeline: Timeline; reload: () => Promise<void>; open: OpenStop[] | null | undefined }

function Floor({ timeline, reload, open, canEdit, stops, followUps }: FloorProps) {
  const days = daysBetween(timeline.from, timeline.to).map((day) => ({ day, minutes: minutesLost(onDay(timeline.stops, day)) }))
  const [chosenDay, setChosenDay] = useState<string | null>(null)
  const [chosenStop, setChosenStop] = useState<string | null>(null)
  const [correcting, setCorrecting] = useState<Stop | null>(null)
  const now = useNow(Boolean(open?.length))

  // Early in the morning there is nothing to see yet, so start with the last day that has stops.
  const today = timeline.to
  const day = chosenDay ?? (open?.length ? today : days.findLast((each) => each.minutes > 0)?.day ?? today)
  const index = days.findIndex((each) => each.day === day)
  const isToday = day === today
  const ofDay = onDay(timeline.stops, day)
  const selected = ofDay.find((stop) => stop.id === chosenStop)
  // Kept after closing, so the panel isn't empty while it closes.
  const [lastSelected, setLastSelected] = useState(selected)
  if (selected && selected !== lastSelected) setLastSelected(selected)
  const nowMinute = isToday ? minuteOfDay(now) : undefined
  const places = ofDay.map((stop) => placeOnDay(stop.startedAt, stop.endedAt))
  const hours = hoursToShow(nowMinute === undefined ? places : [...places, { start: nowMinute, end: nowMinute }])

  function showDay(next: string) {
    setChosenDay(next)
    setChosenStop(null)
  }

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Overview</h1>
          <p role="status">
            {open === null ? <span className="live off">No connection. Showing the last known state.</span>
              : open?.length ? <span className="live bad">{open.map((stop) => lineName(stop.line)).join(' and ')} stopped</span>
              : <span className="live">Live, no line is stopped</span>}
          </p>
        </div>
        <div className="tools day-choice">
          {!isToday && <button onClick={() => showDay(today)}>Today</button>}
          <div className="joined">
            <button className="icon" disabled={index <= 0} onClick={() => showDay(days[index - 1]!.day)}><ChevronLeft aria-hidden size={18} /><span className="sr-only">Previous day</span></button>
            <strong>{isToday ? 'Today' : formatDay(`${day}T12:00:00Z`)}</strong>
            <button className="icon" disabled={isToday} onClick={() => showDay(days[index + 1]!.day)}><ChevronRight aria-hidden size={18} /><span className="sr-only">Next day</span></button>
          </div>
        </div>
      </div>
      {timeline.limitReached && <p className="notice">There are more stops than can be shown here, so the totals are too low.</p>}

      <div className="overview">
        <div>
        <section className="panel floor" aria-label="Lines">
          <div className="lane lane-head" aria-hidden>
            <span>Line</span><HourMarks {...hours} /><span className="end">Lost</span>
          </div>
          {lines.map((line) => {
            const since = open?.find((stop) => stop.line === line)?.startedAt
            const ofLine = ofDay.filter((stop) => stop.line === line)
            return (
              <div key={line} className="lane" role="group" aria-label={lineName(line)}>
                <div className="lane-line">
                  <Machine kind={line === 'FILLING_1' ? 'filling' : 'packing'} stopped={since !== undefined} />
                  <div>
                    <strong>{lineName(line)}</strong>
                    {since ? <Badge tone="bad">Stopped {formatElapsed(now - Date.parse(since))}</Badge>
                      : open ? <Badge tone="good">No stop</Badge> : <Badge tone="quiet">Unknown</Badge>}
                  </div>
                </div>
                <LineStrip key={day} stops={ofLine} hours={hours} now={nowMinute} openSince={isToday ? since : undefined}
                  selected={selected?.id} onSelect={(stop) => setChosenStop(stop.id === chosenStop ? null : stop.id)} />
                <div className="lane-total">
                  <strong><Minutes value={minutesLost(ofLine)} /></strong>
                  <span>{count(ofLine.length, 'stop')}</span>
                </div>
              </div>
            )
          })}
          <p className="legend">
            <span><i className="swatch" />Stop</span><span><i className="swatch no-reason" />Stop without a reason</span>
            {!selected && ofDay.length > 0 && <span>Select a stop for details</span>}
          </p>
        </section>
        <LostTime timeline={timeline} days={days} day={day} onSelect={showDay} />
        </div>

        <div>
          <Reveal open={selected !== undefined}>
            {lastSelected && <SelectedStop stop={lastSelected} onClose={() => setChosenStop(null)}
              {...withCorrection(canEdit, stops.data?.stops.find((each) => each.id === lastSelected.id), setCorrecting)} />}
          </Reveal>
          <Attention timeline={timeline} stops={stops} followUps={followUps} />
          <TopCauses timeline={timeline} />
        </div>
      </div>
      {correcting && <CorrectionDialog stop={correcting} onClose={() => setCorrecting(null)}
        onChanged={async () => { await Promise.all([reload(), stops.reload()]) }} />}
    </>
  )
}

const withCorrection = (canEdit: boolean, stop: Stop | undefined, onCorrect: (stop: Stop) => void) =>
  canEdit && stop ? { onCorrect: () => onCorrect(stop) } : {}

function SelectedStop({ stop, onClose, onCorrect }: { stop: TimelineStop; onClose: () => void; onCorrect?: () => void }) {
  return (
    <section className="panel selected" aria-labelledby="selected">
      <div className="panel-head">
        <h2 id="selected">{reasonName(stop.reason)}</h2>
        <button className="icon" onClick={onClose}><X aria-hidden size={18} /><span className="sr-only">Close details</span></button>
      </div>
      <dl className="facts">
        <div><dt>Line</dt><dd>{lineName(stop.line)}</dd></div>
        <div><dt>Stopped</dt><dd>{formatTime(stop.startedAt)}</dd></div>
        <div><dt>Running again</dt><dd>{formatTime(stop.endedAt)}</dd></div>
        <div><dt>Lost</dt><dd>{formatMinutes(minutesLost([stop]))}</dd></div>
      </dl>
      {!stop.reason && <p className="muted">Only the machine noticed this stop. Ask the operator what happened.</p>}
      {onCorrect && <button onClick={onCorrect}>Correct the reason</button>}
    </section>
  )
}

/** What an engineer should look at first. */
function Attention({ timeline, stops, followUps }: { timeline: Timeline; stops: Loaded<StopList>; followUps: Loaded<FollowUp[]> }) {
  const unclear = stops.data?.stops.filter((stop) => stop.match === 'NEEDS_CHOICE').length ?? 0
  const unexplained = splitWeeks(timeline.stops, timeline.to, Date.now()).thisWeek.filter((stop) => !stop.reason).length
  const due = (followUps.data ?? []).filter((each) => !each.closedAt).sort((a, b) => a.dueDate.localeCompare(b.dueDate))
  const items: { key: string; text: string; detail: string; href: string; badge: ReactNode }[] = [
    ...(unclear ? [{ key: 'unclear', text: `${count(unclear, 'stop')} to match`, detail: 'Several machine stops fit', href: '#/stops?review', badge: <Badge tone="warn">Choose</Badge> }] : []),
    ...(unexplained ? [{ key: 'unexplained', text: `${count(unexplained, 'stop')} without a reason`, detail: 'In the last 7 days', href: '#/causes', badge: <Badge tone="warn">Ask</Badge> }] : []),
    ...due.slice(0, 3).map((each) => ({
      key: each.id, text: `${reasonName(each.reason)} on ${lineName(each.line).toLowerCase()}`, detail: each.assignee, href: '#/follow-ups',
      badge: each.dueDate < factoryDate() ? <Badge tone="bad">Overdue</Badge> : <Badge tone="quiet">Due {formatDate(each.dueDate)}</Badge>,
    })),
  ]
  const failed = stops.error ?? followUps.error
  return (
    <section className="panel" aria-labelledby="attention">
      <div className="panel-head"><h2 id="attention">Needs attention</h2></div>
      {failed && <p className="error" role="alert">This list may be incomplete. {failed.message}</p>}
      {items.length === 0 && !failed && <p className="muted pad">Nothing is waiting for you.</p>}
      <ul className="todo">
        {items.map((item) => <li key={item.key}><a href={item.href}><span><strong>{item.text}</strong>{item.detail}</span>{item.badge}</a></li>)}
      </ul>
    </section>
  )
}

function LostTime({ timeline, days, day, onSelect }: { timeline: Timeline; days: { day: string; minutes: number }[]; day: string; onSelect: (day: string) => void }) {
  const { thisWeek, weekBefore } = splitWeeks(timeline.stops, timeline.to, Date.now())
  return (
    <section className="panel" aria-labelledby="lost">
      <div className="panel-head">
        <h2 id="lost">Lost time per day</h2>
      </div>
      <p className="total"><strong><Minutes value={minutesLost(thisWeek)} /></strong> in 7 days <Change now={minutesLost(thisWeek)} before={minutesLost(weekBefore)} /></p>
      <DayColumns days={days} selected={day} onSelect={onSelect} />
    </section>
  )
}

function TopCauses({ timeline }: { timeline: Timeline }) {
  const { thisWeek } = splitWeeks(timeline.stops, timeline.to, Date.now())
  const causes = [...Map.groupBy(thisWeek, (stop) => stop.reason)]
    .map(([reason, stops]: [Reason | null, TimelineStop[]]) => ({ reason, minutes: minutesLost(stops) }))
    .sort((a, b) => b.minutes - a.minutes).slice(0, 7)
  return (
    <section className="panel" aria-labelledby="top">
      <div className="panel-head"><h2 id="top">Top causes, 7 days</h2><a href="#/causes">All causes</a></div>
      {causes.length === 0 && <p className="muted pad">No stops in the last 7 days.</p>}
      <ol className="ranking">
        {causes.map(({ reason, minutes }) => (
          <li key={reason ?? 'none'}>
            <span>{reasonName(reason)}</span><span>{formatMinutes(minutes)}</span>
            <i className={reason ? undefined : 'unknown'} style={{ width: `${(minutes / Math.max(1, causes[0]!.minutes)) * 100}%` }} />
          </li>
        ))}
      </ol>
    </section>
  )
}
