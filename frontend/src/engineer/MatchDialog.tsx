import { useState } from 'react'
import { call, type Candidate, type Stop } from '../api'
import { lineName } from '../catalog'
import { formatTime } from '../format'
import { Dialog } from '../ui/Dialog'
import { Section } from '../ui/Section'
import { useAction } from '../ui/useAction'
import { useApi } from '../ui/useApi'

type Props = { stop: Stop; onClose: () => void; onChanged: () => Promise<void> }

export function MatchDialog({ stop, onClose, onChanged }: Props) {
  const candidates = useApi<Candidate[]>(`/api/stops/${stop.id}/match-candidates`)
  const [choice, setChoice] = useState<string | null>(null)
  const save = useAction(async () => {
    if (!choice) throw new Error('Choose one of the answers.')
    await call('POST', `/api/stops/${stop.id}/match`, { machineStopId: choice })
    onClose()
    void onChanged()
  })

  return (
    <Dialog title="Which machine stop was it?" submit="Save choice" busy={save.busy} error={save.error}
      onSubmit={() => void save.run()} onClose={onClose}>
      <p>{stop.operator} recorded {lineName(stop.line)} from {formatTime(stop.startedAt)} to {formatTime(stop.endedAt)}.</p>
      <Section state={candidates}>
        {(data) => (
          <fieldset>
            <legend>The machine reported</legend>
            {data.map((machine) => (
              <label key={machine.id} className="radio">
                <input type="radio" name="machine" checked={choice === machine.id} onChange={() => setChoice(machine.id)} />
                {formatTime(machine.startedAt)} to {formatTime(machine.endedAt)}
              </label>
            ))}
            <label className="radio">
              <input type="radio" name="machine" checked={choice === 'none'} onChange={() => setChoice('none')} />
              None of these
            </label>
          </fieldset>
        )}
      </Section>
    </Dialog>
  )
}
