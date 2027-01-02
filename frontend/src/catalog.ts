import catalog from './catalog.json'

export type Line = keyof typeof catalog.lines
export type Reason = keyof typeof catalog.reasons

export const lines = Object.keys(catalog.lines) as Line[]
export const reasons = Object.keys(catalog.reasons) as Reason[]
export const lineName = (line: Line) => catalog.lines[line]
/** Null means that only the machine reported the stop. */
export const reasonName = (reason: Reason | null) => (reason ? catalog.reasons[reason] : 'No reason given')

export const isLine = (value: unknown): value is Line => lines.includes(value as Line)
export const isReason = (value: unknown): value is Reason => reasons.includes(value as Reason)
