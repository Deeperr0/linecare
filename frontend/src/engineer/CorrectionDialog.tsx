import { useState } from 'react'
import { ApiError, call, type Stop } from '../api'
import { lineName, type Reason, reasonName, reasons } from '../catalog'
import { formatTime } from '../format'
import { Dialog } from '../ui/Dialog'
import { useAction } from '../ui/useAction'

type Props = { stop: Stop; onClose: () => void; onChanged: () => Promise<void> }

export function CorrectionDialog({ stop, onClose, onChanged }: Props) {
  const choices = reasons.filter((reason) => reason !== stop.reason)
  const [newReason, setNewReason] = useState<Reason>(choices[0]!)
  const save = useAction(async () => {
    try {
      // The reason we saw goes along, so a colleague's newer correction isn't overwritten.
      await call('POST', `/api/stops/${stop.id}/reason-corrections`, { oldReason: stop.reason, newReason })
    } catch (error) {
      if (error instanceof ApiError && error.code === 'reason_changed') {
        void onChanged()
        throw new Error('Someone else just changed this reason. Close this to see the new one.')
      }
      throw error
    }
    onClose()
    void onChanged()
  })

  return (
    <Dialog title="Correct the reason" submit="Save correction" busy={save.busy} error={save.error}
      onSubmit={() => void save.run()} onClose={onClose}>
      <p>{lineName(stop.line)}, {formatTime(stop.startedAt)}. Now: {reasonName(stop.reason)}. The operator's own answer is kept.</p>
      <label>
        New reason
        <select value={newReason} onChange={(event) => setNewReason(event.target.value as Reason)}>
          {choices.map((reason) => <option key={reason} value={reason}>{reasonName(reason)}</option>)}
        </select>
      </label>
    </Dialog>
  )
}
