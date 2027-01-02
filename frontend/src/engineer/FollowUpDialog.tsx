import { useState } from 'react'
import { call, type FollowUp } from '../api'
import { type Line, lineName, lines, type Reason, reasonName } from '../catalog'
import { factoryDate } from '../format'
import { Dialog } from '../ui/Dialog'
import { useAction } from '../ui/useAction'

export function FollowUpDialog({ reason, line: chosen, onClose }: { reason: Reason; line: Line | null; onClose: () => void }) {
  // Made once per dialog, so a second try after a lost answer can't create two.
  const [id] = useState(() => crypto.randomUUID())
  const [line, setLine] = useState<Line | ''>(chosen ?? '')
  const [assignee, setAssignee] = useState('')
  const [dueDate, setDueDate] = useState(() => factoryDate(7))
  const save = useAction(async () => {
    await call<FollowUp>('PUT', `/api/follow-ups/${id}`, { line, reason, assignee, dueDate })
    onClose()
    location.hash = '#/follow-ups'
  })

  return (
    <Dialog title={`Follow up on ${reasonName(reason).toLowerCase()}`} submit="Assign" busy={save.busy} error={save.error}
      onSubmit={() => void save.run()} onClose={onClose}>
      <label>
        Line
        <select required value={line} onChange={(event) => setLine(event.target.value as Line)}>
          <option value="" disabled>Choose a line</option>
          {lines.map((each) => <option key={each} value={each}>{lineName(each)}</option>)}
        </select>
      </label>
      <label>
        Who takes care of it
        <input required maxLength={80} pattern=".*\S.*" title="Enter a name" autoComplete="off" value={assignee}
          onChange={(event) => setAssignee(event.target.value)} />
      </label>
      <label>
        Due
        <input type="date" required min={factoryDate()} max={factoryDate(365)} value={dueDate}
          onChange={(event) => setDueDate(event.target.value)} />
      </label>
    </Dialog>
  )
}
