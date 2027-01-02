import { useState } from 'react'
import { call, type FollowUp, type Impact } from '../api'
import { lineName, reasonName } from '../catalog'
import { factoryDate, formatDate, formatDay, formatMinutes } from '../format'
import { Badge, Person } from '../ui/Badge'
import { Dialog } from '../ui/Dialog'
import { Section } from '../ui/Section'
import { useAction } from '../ui/useAction'
import { useApi } from '../ui/useApi'

export function FollowUpsPage({ canEdit }: { canEdit: boolean }) {
  const followUps = useApi<FollowUp[]>('/api/follow-ups')
  const [closing, setClosing] = useState<FollowUp | null>(null)

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Follow-ups</h1>
          <p>Who takes care of which cause, and whether it helped</p>
        </div>
      </div>
      <Section state={followUps}>
        {(all) => {
          const open = all.filter((each) => !each.closedAt).sort((a, b) => a.dueDate.localeCompare(b.dueDate))
          const closed = all.filter((each) => each.closedAt)
          return (
            <>
              <section aria-labelledby="open">
                <h2 id="open">Open</h2>
                {open.length === 0 ? (
                  <p className="empty">Nothing is open. {canEdit && <>Go to the <a href="#/causes">top causes</a> and assign one.</>}</p>
                ) : (
                  <ul className="panel follow-ups">
                    {open.map((each) => (
                      <li key={each.id}>
                        <div>
                          <strong>{reasonName(each.reason)} on {lineName(each.line).toLowerCase()}</strong>
                        </div>
                        <Person name={each.assignee} />
                        <span>{each.dueDate < factoryDate() ? <Badge tone="bad">Overdue since {formatDate(each.dueDate)}</Badge> : <Badge tone="quiet">Due {formatDate(each.dueDate)}</Badge>}</span>
                        {canEdit && <button onClick={() => setClosing(each)}>Close<span className="sr-only"> {reasonName(each.reason)}</span></button>}
                      </li>
                    ))}
                  </ul>
                )}
              </section>
              {closed.length > 0 && (
                <section aria-labelledby="closed">
                  <h2 id="closed">Closed</h2>
                  <ul className="panel follow-ups">
                    {closed.map((each, index) => <ClosedFollowUp key={each.id} followUp={each} startOpen={index === 0} />)}
                  </ul>
                </section>
              )}
            </>
          )
        }}
      </Section>
      {closing && <CloseDialog followUp={closing} onClose={() => setClosing(null)} onChanged={followUps.reload} />}
    </>
  )
}

function CloseDialog({ followUp, onClose, onChanged }: { followUp: FollowUp; onClose: () => void; onChanged: () => Promise<void> }) {
  const save = useAction(async () => {
    await call('POST', `/api/follow-ups/${followUp.id}/close`)
    onClose()
    void onChanged()
  })
  return (
    <Dialog title="Close this follow-up?" submit="Close follow-up" busy={save.busy} error={save.error}
      onSubmit={() => void save.run()} onClose={onClose}>
      <p>{reasonName(followUp.reason)} on {lineName(followUp.line).toLowerCase()}. Closing can't be undone. From tomorrow, LineCare counts 7 days to compare with the 7 days before today.</p>
    </Dialog>
  )
}

function ClosedFollowUp({ followUp, startOpen }: { followUp: FollowUp; startOpen: boolean }) {
  // Each comparison reads many stops, so it is only loaded when someone wants to see it.
  const [open, setOpen] = useState(startOpen)
  return (
    <li className="closed">
      <div>
        <strong>{reasonName(followUp.reason)} on {lineName(followUp.line).toLowerCase()}</strong>
      </div>
      <Person name={followUp.assignee} />
      <span><Badge tone="good">Closed {formatDay(followUp.closedAt!)}</Badge></span>
      <button aria-expanded={open} onClick={() => setOpen(!open)}>{open ? 'Hide' : 'Show'} before and after</button>
      {open && <ImpactSection id={followUp.id} />}
    </li>
  )
}

function ImpactSection({ id }: { id: string }) {
  return <div className="impact"><Section state={useApi<Impact>(`/api/follow-ups/${id}/impact`)}>{(impact) => <ImpactBars impact={impact} />}</Section></div>
}

export function ImpactBars({ impact: { minutesBefore, minutesAfter, readyOn } }: { impact: Impact }) {
  if (minutesAfter === null) {
    return <p>Not enough days yet. {formatMinutes(minutesBefore)} were lost in the 7 days before closing. The comparison is ready on {formatDate(readyOn)}.</p>
  }
  const longest = Math.max(1, minutesBefore, minutesAfter)
  const rows = [['7 days before', minutesBefore], ['7 days after', minutesAfter]] as const
  return (
    <>
      <dl className="before-after">
        {rows.map(([label, minutes]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd className="bar-space">
              <span className={label === '7 days after' ? 'bar' : 'bar earlier'} style={{ width: `${(minutes / longest) * 100}%` }} />
              <span className="value">{minutes === 0 ? 'nothing lost' : formatMinutes(minutes)}</span>
            </dd>
          </div>
        ))}
      </dl>
      <p className="hint">This alone doesn't prove that the follow-up made the difference.</p>
    </>
  )
}
