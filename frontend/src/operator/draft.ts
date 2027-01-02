import { isLine, isReason, type Line, type Reason } from '../catalog'

/** The stop that is being recorded. It has its final ID from the first tap on. */
export type Draft = {
  id: string
  line: Line
  startedAt: string
  endedAt: string | null
  reason: Reason | null
  machineStopId: string | null
}

const draftKey = (uid: string) => `linecare-draft-${uid}`
const lineKey = 'linecare-line'

/** Stored data can be old or damaged, so it is checked like any other input. */
export function loadDraft(uid: string): Draft | null {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(draftKey(uid)) ?? 'null')
    if (typeof value !== 'object' || value === null) return null
    const { id, line, startedAt, endedAt, reason, machineStopId } = value as Record<string, unknown>
    const isTime = (time: unknown): time is string => typeof time === 'string' && !Number.isNaN(Date.parse(time))
    if (typeof id !== 'string' || !isLine(line) || !isTime(startedAt)) return null
    return {
      id,
      line,
      startedAt,
      endedAt: isTime(endedAt) ? endedAt : null,
      reason: isReason(reason) ? reason : null,
      machineStopId: typeof machineStopId === 'string' ? machineStopId : null,
    }
  } catch {
    return null
  }
}

export function saveDraft(uid: string, draft: Draft | null) {
  if (draft) localStorage.setItem(draftKey(uid), JSON.stringify(draft))
  else localStorage.removeItem(draftKey(uid))
}

/** The tablet usually stays at one line. */
export function loadLine(): Line {
  const line = localStorage.getItem(lineKey)
  return isLine(line) ? line : 'FILLING_1'
}

export const saveLine = (line: Line) => localStorage.setItem(lineKey, line)
