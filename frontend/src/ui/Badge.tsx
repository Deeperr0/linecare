import type { ReactNode } from 'react'

/** A small status label. The text says it too, so colour is never the only sign. */
export function Badge({ tone, children }: { tone: 'good' | 'bad' | 'warn' | 'quiet'; children: ReactNode }) {
  return <span className={`badge ${tone}`}>{children}</span>
}

/** Initials in a circle, next to a name. */
export function Person({ name }: { name: string }) {
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]!.toUpperCase()).join('')
  return <span className="person"><i aria-hidden>{initials}</i>{name}</span>
}
