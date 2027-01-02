import { Check } from 'lucide-react'
import { useCallback, useEffect, useState, useSyncExternalStore } from 'react'
import type { User } from '../auth'
import { type Line, lineName, lines, type Reason, reasonName, reasons } from '../catalog'
import { formatElapsed, formatMinutes, formatTime, minutesBetween } from '../format'
import { Header } from '../ui/Header'
import { useNow } from '../ui/useNow'
import { type Draft, loadDraft, loadLine, saveDraft, saveLine } from './draft'
import { stopQueue } from './stop-queue'
import { UnsentStops } from './UnsentStops'
import { useCurrentStop } from './useCurrentStop'

export function OperatorScreen({ user }: { user: User }) {
  const [draft, setDraftState] = useState<Draft | null>(() => loadDraft(user.uid))
  const [line, setLineState] = useState<Line>(() => draft?.line ?? loadLine())
  const [lastSaved, setLastSaved] = useState<Draft | null>(null)
  const [error, setError] = useState<string | null>(null)
  const unsent = useSyncExternalStore(stopQueue.subscribe, stopQueue.items)
  const machine = useCurrentStop(line)
  const now = useNow(draft !== null && draft.endedAt === null)

  useEffect(() => {
    const tryNow = () => void stopQueue.retry()
    stopQueue.refresh().then(tryNow, () => setError("This tablet can't store stops. Close private browsing and reload."))
    // Only hints that it may be worth trying. Sending decides whether there is a connection.
    window.addEventListener('online', tryNow)
    // Asks the browser not to clear our data when space runs low.
    void navigator.storage?.persist?.()
    return () => {
      window.removeEventListener('online', tryNow)
      stopQueue.stop()
    }
  }, [])

  const setDraft = useCallback((next: Draft | null) => {
    try {
      saveDraft(user.uid, next)
    } catch {
      setError("This tablet can't store the stop. Keep this page open until you have finished it.")
    }
    setDraftState(next)
  }, [user.uid])

  function setLine(next: Line) {
    setLineState(next)
    saveLine(next)
    setLastSaved(null)
  }

  function start(startedAt: string, machineStopId: string | null) {
    setLastSaved(null)
    setError(null)
    setDraft({ id: crypto.randomUUID(), line, startedAt, endedAt: null, reason: null, machineStopId })
  }

  /** Changes the draft. As soon as it has an end and a reason, it moves to the queue. */
  async function change(changes: Partial<Draft>) {
    if (!draft) return
    const next = { ...draft, ...changes }
    setDraft(next)
    const { id, endedAt, reason } = next
    if (!endedAt || !reason) return
    try {
      // First into the queue, then clear the draft. A crash in between leaves both, with
      // the same ID, and that is still one stop.
      await stopQueue.add(id, { line: next.line, startedAt: next.startedAt, endedAt, reason, machineStopId: next.machineStopId })
      setDraft(null)
      setLastSaved(next)
      setError(null)
    } catch {
      setError("The stop couldn't be saved on this tablet. Choose the reason again to retry.")
    }
  }

  function runningAgain() {
    // At least a second, because an end must be after the start.
    const end = Math.max(Date.now(), Date.parse(draft!.startedAt) + 1000)
    void change({ endedAt: new Date(end).toISOString() })
  }

  const reported = machine?.machineStopId && machine.machineStopId !== lastSaved?.machineStopId ? machine : null
  const isSent = lastSaved !== null && !unsent.some((item) => item.id === lastSaved.id)

  return (
    <>
      <Header user={user}>
        <label className="line-choice">
          <span className="sr-only">Line</span>
          <select value={line} disabled={draft !== null} onChange={(event) => setLine(event.target.value as Line)}>
            {lines.map((each) => <option key={each} value={each}>{lineName(each)}</option>)}
          </select>
        </label>
      </Header>
      <main className="operator">
        {error && <p className="error" role="alert">{error}</p>}

        {!draft ? (
          <section className={reported ? 'andon reported' : 'andon running'} aria-labelledby="state">
            <div>
              <h1 id="state">{reported ? `The machine stopped at ${formatTime(reported.startedAt!)}` : `${lineName(line)} is running`}</h1>
              {lastSaved && (
                <p role="status" className="saved">
                  <Check aria-hidden size={20} />
                  {reasonName(lastSaved.reason)}, {formatMinutes(minutesBetween(lastSaved.startedAt, lastSaved.endedAt!))}.{' '}
                  {isSent ? 'Sent.' : 'Saved on this tablet.'}
                </p>
              )}
            </div>
            {reported ? (
              <button className="huge" onClick={() => start(reported.startedAt!, reported.machineStopId)}>Add the reason</button>
            ) : (
              <button className="huge" onClick={() => start(new Date().toISOString(), null)}>Line stopped</button>
            )}
          </section>
        ) : (
          <>
            <section className={draft.endedAt ? 'andon ended' : 'andon stopped'} aria-labelledby="state">
              <div>
                <h1 id="state">{lineName(draft.line)} {draft.endedAt ? 'stood still' : 'is stopped'}</h1>
                <p className="elapsed" role={draft.endedAt ? undefined : 'timer'}>
                  {draft.endedAt ? formatMinutes(minutesBetween(draft.startedAt, draft.endedAt)) : formatElapsed(now - Date.parse(draft.startedAt))}
                </p>
                <p>
                  {draft.endedAt ? `${formatTime(draft.startedAt)} to ${formatTime(draft.endedAt)}` : `Since ${formatTime(draft.startedAt)}`}
                </p>
              </div>
              {!draft.endedAt && <button className="huge" onClick={runningAgain}>Running again</button>}
            </section>
            <ReasonChoice draft={draft} onChoose={(reason) => void change({ reason })} />
            <button className="quiet" onClick={() => setDraft(null)}>It didn't stop, remove this</button>
          </>
        )}

        <UnsentStops
          items={unsent}
          uid={user.uid}
          onRetry={(id) => void stopQueue.retry(id)}
          onDiscard={(id) => void stopQueue.discard(id)}
        />
      </main>
    </>
  )
}

function ReasonChoice({ draft, onChoose }: { draft: Draft; onChoose: (reason: Reason) => void }) {
  return (
    <section aria-labelledby="why">
      <h2 id="why">Why did it stop?</h2>
      <div className="reasons">
        {reasons.map((reason) => (
          <button key={reason} aria-pressed={draft.reason === reason} onClick={() => onChoose(reason)}>
            {reasonName(reason)}
            {draft.reason === reason && <Check aria-hidden size={22} />}
          </button>
        ))}
      </div>
      {draft.reason && !draft.endedAt && <p className="hint">You can still change it. The stop is saved when the line runs again.</p>}
    </section>
  )
}
