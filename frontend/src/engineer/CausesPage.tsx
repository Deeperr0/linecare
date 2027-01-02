import { ChevronDown, Plus } from 'lucide-react'
import { useId, useState } from 'react'
import type { Cause, Causes, FollowUp, Timeline } from '../api'
import { type Line, lineName, lines, type Reason, reasonName } from '../catalog'
import { formatDate, formatMinutes } from '../format'
import { Reveal } from '../ui/Reveal'
import { Section } from '../ui/Section'
import { useApi } from '../ui/useApi'
import { DayColumns } from './DayColumns'
import { FollowUpDialog } from './FollowUpDialog'
import { LineFilter } from './LineFilter'
import { Change, Spark } from './Change'
import { daysBetween, minutesLost, onDay, splitWeeks } from './timeline'

type Assign = (reason: Reason, line: Line | null) => void
type Details = { timeline?: Timeline | undefined; followUps?: FollowUp[] | undefined; line: Line | '' }

export function CausesPage({ canEdit }: { canEdit: boolean }) {
  const [line, setLine] = useState<Line | ''>('')
  const [assigning, setAssigning] = useState<{ reason: Reason; line: Line | null } | null>(null)
  const causes = useApi<Causes>(`/api/causes/top${line ? `?line=${line}` : ''}`)
  const timeline = useApi<Timeline>('/api/timeline')
  const followUps = useApi<FollowUp[]>('/api/follow-ups')

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Causes</h1>
          <p>What cost the most time in the last 7 days</p>
        </div>
        <div className="tools"><LineFilter value={line} onChange={setLine} /></div>
      </div>
      <Section state={causes}>
        {(data) => (
          <CauseList data={data} details={{ timeline: timeline.data, followUps: followUps.data, line }}
            {...(canEdit ? { onAssign: (reason: Reason, only: Line | null) => setAssigning({ reason, line: only }) } : {})} />
        )}
      </Section>
      {assigning && <FollowUpDialog {...assigning} onClose={() => setAssigning(null)} />}
    </>
  )
}

export function CauseList({ data, details, onAssign }: { data: Causes; details: Details; onAssign?: Assign }) {
  const top = data.causes[0]
  // The biggest cause starts open, so it is clear that there is more behind each row.
  const [open, setOpen] = useState<Reason | null | undefined>(top?.reason)
  const total = data.causes.reduce((sum, cause) => sum + cause.minutes, 0)
  const period = `${formatDate(data.from)} to ${formatDate(data.to)}`
  if (!top) {
    return <p className="empty">No stops from {period}. Once an operator records one, its reason shows up here.</p>
  }

  return (
    <>
      <p className="lead">
        <strong>{formatMinutes(total)}</strong> lost from {period}. {reasonName(top.reason)} cost the most.
      </p>
      {data.limitReached && <p className="notice">There are more stops than can be added up here, so these totals are too low.</p>}
      <div className="panel">
      <div className="cause columns-head" aria-hidden>
        <span>Cause</span><span>Lost time</span><span>Share</span><span>Stops</span><span>Week before</span><span>14 days</span>
      </div>
      <ul className="causes">
        {data.causes.map((cause) => (
          <CauseRow key={cause.reason ?? 'none'} cause={cause} total={Math.max(1, total)} longest={Math.max(1, top.minutes)} details={details}
            open={open === cause.reason} onToggle={() => setOpen(open === cause.reason ? undefined : cause.reason)}
            {...(onAssign ? { onAssign } : {})} />
        ))}
      </ul>
      </div>
      <p className="hint">A stop counts on the day it started. If the machine reported it too, the machine's times count.</p>
    </>
  )
}

type RowProps = { cause: Cause; total: number; longest: number; details: Details; open: boolean; onToggle: () => void; onAssign?: Assign }

function CauseRow({ cause, total, longest, details, open, onToggle, onAssign }: RowProps) {
  const panel = useId()
  const { timeline, line } = details
  const history = timeline?.stops.filter((stop) => stop.reason === cause.reason && (!line || stop.line === line))
  return (
    <li>
      <button className="cause" aria-expanded={open} aria-controls={panel} onClick={onToggle}>
        <span className="cause-name">{reasonName(cause.reason)}</span>
        <span className="bar-space">
          <span className={cause.reason ? 'bar' : 'bar unknown'} style={{ width: `${(cause.minutes / longest) * 100}%` }} />
          <span className="value">{formatMinutes(cause.minutes)}</span>
        </span>
        <span className="share">{Math.round((cause.minutes / total) * 100)} %</span>
        <span className="number">{cause.stops}<span className="sr-only"> stops</span></span>
        {timeline && history ? <Change now={cause.minutes} before={minutesLost(splitWeeks(history, timeline.to, Date.now()).weekBefore)} /> : <span />}
        {timeline && history ? <Spark values={daysBetween(timeline.from, timeline.to).map((day) => minutesLost(onDay(history, day)))} /> : <span />}
        <ChevronDown aria-hidden size={20} />
      </button>
      <Reveal id={panel} open={open}><CauseDetail reason={cause.reason} details={details} {...(onAssign ? { onAssign } : {})} /></Reveal>
    </li>
  )
}

function CauseDetail({ reason, details: { timeline, followUps, line }, onAssign }: { reason: Reason | null; details: Details; onAssign?: Assign }) {
  if (!timeline) return <p className="cause-detail muted">The history isn't loaded yet.</p>
  const stops = timeline.stops.filter((stop) => stop.reason === reason && (!line || stop.line === line))
  const byLine = lines.map((each) => ({ line: each, minutes: minutesLost(stops.filter((stop) => stop.line === each)) }))
    .filter((each) => each.minutes > 0)
  const open = followUps?.filter((each) => each.reason === reason && !each.closedAt && (!line || each.line === line)) ?? []

  return (
    <div className="cause-detail">
      <div>
        <h3>Each day for 2 weeks</h3>
        <DayColumns days={daysBetween(timeline.from, timeline.to).map((day) => ({ day, minutes: minutesLost(onDay(stops, day)) }))} />
      </div>
      <div>
        <h3>Where, in those 2 weeks</h3>
        <dl className="where">
          {byLine.map((each) => <div key={each.line}><dt>{lineName(each.line)}</dt><dd>{formatMinutes(each.minutes)}</dd></div>)}
        </dl>
        {open.map((each) => <p key={each.id}>{each.assignee} is working on it on {lineName(each.line).toLowerCase()}, due {formatDate(each.dueDate)}.</p>)}
        {!reason && <p className="muted">Only the machine noticed these. Ask the operators what happened.</p>}
        {reason && onAssign && (
          <button className={open.length ? undefined : 'primary'} onClick={() => onAssign(reason, line || (byLine.length === 1 ? byLine[0]!.line : null))}>
            <Plus aria-hidden size={16} />Assign a follow-up<span className="sr-only"> for {reasonName(reason)}</span>
          </button>
        )}
      </div>
    </div>
  )
}
