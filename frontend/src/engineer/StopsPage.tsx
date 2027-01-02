import { useState } from 'react'
import type { Stop, StopList } from '../api'
import { type Line, lineName, type Reason, reasonName, reasons } from '../catalog'
import { count, formatDay, formatMinutes, formatTime, minutesBetween } from '../format'
import { Badge } from '../ui/Badge'
import { Section } from '../ui/Section'
import { useApi } from '../ui/useApi'
import { CorrectionDialog } from './CorrectionDialog'
import { LineFilter } from './LineFilter'
import { MatchDialog } from './MatchDialog'

const matchText = {
  MATCHED: 'Confirmed',
  UNMATCHED: 'Not reported',
  NO_MATCH: 'Not reported',
  NEEDS_CHOICE: 'Several fit',
} as const

export function StopsPage({ canEdit, startWithReview }: { canEdit: boolean; startWithReview: boolean }) {
  const [line, setLine] = useState<Line | ''>('')
  const [reason, setReason] = useState<Reason | ''>('')
  const [review, setReview] = useState(startWithReview)
  const [correcting, setCorrecting] = useState<Stop | null>(null)
  const [matching, setMatching] = useState<Stop | null>(null)
  const stops = useApi<StopList>(`/api/stops?days=7${line ? `&line=${line}` : ''}`)

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Stops</h1>
          <p>The last 7 days</p>
        </div>
        <div className="tools">
          <label className="check"><input type="checkbox" checked={review} onChange={(event) => setReview(event.target.checked)} />Only open questions</label>
          <label className="inline">
            <span className="sr-only">Reason</span>
            <select value={reason} onChange={(event) => setReason(event.target.value as Reason | '')}>
              <option value="">All reasons</option>
              {reasons.map((each) => <option key={each} value={each}>{reasonName(each)}</option>)}
            </select>
          </label>
          <LineFilter value={line} onChange={setLine} />
        </div>
      </div>
      <Section state={stops}>
        {(data) => {
          const shown = data.stops.filter((stop) => (!reason || stop.reason === reason) && (!review || stop.match === 'NEEDS_CHOICE'))
          const filtered = Boolean(line || reason || review)
          return shown.length === 0 ? (
          <div className="panel empty">
            <p>{filtered ? 'No stop fits these filters.' : 'No stops were recorded in the last 7 days.'}</p>
            {filtered && <button onClick={() => { setLine(''); setReason(''); setReview(false) }}>Clear the filters</button>}
          </div>
        ) : (
          <>
            {data.limitReached && <p className="notice">Only the newest 200 stops are shown.</p>}
            <div className="scroll" tabIndex={0} role="region" aria-label="Stops of the last 7 days">
              <table className="stops">
                <thead>
                  <tr>
                    <th scope="col">Start</th><th scope="col">Line</th><th scope="col">Reason</th>
                    <th scope="col" className="end">Lost time</th><th scope="col">Recorded by</th><th scope="col">Machine</th>
                    {canEdit && <th scope="col"><span className="sr-only">Action</span></th>}
                  </tr>
                </thead>
                {[...Map.groupBy(shown, (stop) => formatDay(stop.startedAt))].map(([day, stops]) => (
                <tbody key={day}>
                  <tr className="day"><th scope="rowgroup" colSpan={canEdit ? 7 : 6}>{day}</th></tr>
                  {stops.map((stop) => (
                    <tr key={stop.id}>
                      <td>{formatTime(stop.startedAt)}</td>
                      <td>{lineName(stop.line)}</td>
                      <td>
                        {reasonName(stop.reason)}
                        {stop.reason !== stop.originalReason && <span className="was">Operator said {reasonName(stop.originalReason).toLowerCase()}</span>}
                      </td>
                      <td className="end">{formatMinutes(minutesBetween(stop.startedAt, stop.endedAt))}</td>
                      <td>{stop.operator}</td>
                      <td>
                        {canEdit && stop.match === 'NEEDS_CHOICE'
                          ? <button onClick={() => setMatching(stop)}>Choose machine stop</button>
                          : <Badge tone={stop.match === 'MATCHED' ? 'good' : stop.match === 'NEEDS_CHOICE' ? 'warn' : 'quiet'}>{matchText[stop.match]}</Badge>}
                      </td>
                      {canEdit && (
                        <td className="end">
                          <button onClick={() => setCorrecting(stop)}>Correct<span className="sr-only"> the reason {reasonName(stop.reason)} from {formatTime(stop.startedAt)}</span></button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
                ))}
              </table>
            </div>
            <p className="hint">{count(shown.length, 'stop')}, {formatMinutes(shown.reduce((sum, stop) => sum + minutesBetween(stop.startedAt, stop.endedAt), 0))} in total</p>
          </>
        )
        }}
      </Section>
      {correcting && <CorrectionDialog stop={correcting} onClose={() => setCorrecting(null)} onChanged={stops.reload} />}
      {matching && <MatchDialog stop={matching} onClose={() => setMatching(null)} onChanged={stops.reload} />}
    </>
  )
}
