import { CircleAlert, CloudOff, Send } from 'lucide-react'
import { useState } from 'react'
import { lineName, reasonName } from '../catalog'
import { count, formatMinutes, formatTime, minutesBetween } from '../format'
import type { UnsentStop } from './stop-queue'

type Props = {
  items: readonly UnsentStop[]
  uid: string
  onRetry: (id?: string) => void
  onDiscard: (id: string) => void
}

/** Shows which stops exist only on this tablet. */
export function UnsentStops({ items, uid, onRetry, onDiscard }: Props) {
  const mine = items.filter((item) => item.owner === uid)
  const others = items.length - mine.length
  const waiting = mine.filter((item) => item.state === 'waiting')

  return (
    <section className="unsent" aria-labelledby="unsent-title">
      <div className="title-row">
        <h2 id="unsent-title" aria-live="polite">
          {mine.length ? <CloudOff aria-hidden size={22} /> : <Send aria-hidden size={22} />}
          {mine.length ? `${mine.length} not sent` : 'Everything is sent'}
        </h2>
        {waiting.length > 0 && <button onClick={() => onRetry()}>Send now</button>}
      </div>
      {waiting.length > 0 && (
        <p className="hint">Saved on this tablet. {waiting.length === 1 ? 'It is' : 'They are'} sent when the connection is back.</p>
      )}
      {mine.length > 0 && (
        <ul className="rows">
          {mine.map((item) => <UnsentRow key={item.id} item={item} onRetry={onRetry} onDiscard={onDiscard} />)}
        </ul>
      )}
      {others > 0 && (
        <p className="hint">{count(others, 'stop')} from someone else on this tablet. They have to sign in to send {others === 1 ? 'it' : 'them'}.</p>
      )}
    </section>
  )
}

function UnsentRow({ item, onRetry, onDiscard }: { item: UnsentStop } & Pick<Props, 'onRetry' | 'onDiscard'>) {
  const [asking, setAsking] = useState(false)
  const { line, startedAt, endedAt, reason } = item.data
  return (
    <li>
      <div>
        <strong>{reasonName(reason)}</strong>
        <span>{lineName(line)}, {formatTime(startedAt)} to {formatTime(endedAt)}, {formatMinutes(minutesBetween(startedAt, endedAt))}</span>
      </div>
      {item.state === 'needs-attention' && (
        <div className="refused">
          <p className="error"><CircleAlert aria-hidden size={18} />Needs attention. {item.refusal}</p>
          {asking ? (
            <div className="actions">
              <span>Delete this stop for good?</span>
              <button onClick={() => setAsking(false)}>Keep it</button>
              <button className="danger" onClick={() => onDiscard(item.id)}>Delete</button>
            </div>
          ) : (
            <div className="actions">
              <button className="quiet" onClick={() => setAsking(true)}>Delete</button>
              <button onClick={() => onRetry(item.id)}>Try again</button>
            </div>
          )}
        </div>
      )}
    </li>
  )
}
