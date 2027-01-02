import { type ReactNode, useEffect, useState } from 'react'

/** Opens and closes smoothly. The content stays just long enough to be seen closing. */
export function Reveal({ open, id, children }: { open: boolean; id?: string; children: ReactNode }) {
  const [present, setPresent] = useState(open)
  if (open && !present) setPresent(true)
  useEffect(() => {
    if (open) return
    const timer = setTimeout(() => setPresent(false), 260)
    return () => clearTimeout(timer)
  }, [open])
  return <div id={id} className="reveal" data-open={open} inert={!open}>{present && <div>{children}</div>}</div>
}
