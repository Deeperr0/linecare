import { type ReactNode, useId, useLayoutEffect, useRef } from 'react'

type Props = {
  title: string
  submit: string
  busy: boolean
  error: string | null
  onSubmit: () => void
  onClose: () => void
  children: ReactNode
}

/** The browser's own dialog: it keeps the keyboard focus inside and closes with Escape. */
export function Dialog({ title, submit, busy, error, onSubmit, onClose, children }: Props) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()

  // Layout effect: it closes the dialog while it is still on the page. Only then
  // does the browser put the keyboard focus back on the button that opened it.
  useLayoutEffect(() => {
    const dialog = ref.current
    dialog?.showModal()
    return () => dialog?.close()
  }, [])

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault()
        if (!busy) onClose()
      }}
    >
      <form
        onSubmit={(event) => {
          event.preventDefault()
          onSubmit()
        }}
      >
        <h2 id={titleId}>{title}</h2>
        {children}
        {error && <p className="error" role="alert">{error}</p>}
        <div className="actions">
          <button type="button" className="quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="submit" className="primary" disabled={busy}>{busy ? 'Saving' : submit}</button>
        </div>
      </form>
    </dialog>
  )
}
