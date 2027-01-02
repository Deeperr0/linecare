import { token } from './auth'
import type { Line, Reason } from './catalog'

export type Match = 'UNMATCHED' | 'MATCHED' | 'NEEDS_CHOICE' | 'NO_MATCH'
export type Stop = {
  id: string
  line: Line
  startedAt: string
  endedAt: string
  originalReason: Reason
  reason: Reason
  operator: string
  match: Match
}
export type StopList = { stops: Stop[]; limitReached: boolean }
export type Cause = { reason: Reason | null; minutes: number; stops: number }
export type Causes = { from: string; to: string; causes: Cause[]; limitReached: boolean }
export type FollowUp = {
  id: string
  line: Line
  reason: Reason
  assignee: string
  dueDate: string
  createdBy: string
  closedBy: string | null
  closedAt: string | null
}
export type Impact = { minutesBefore: number; minutesAfter: number | null; readyOn: string }
export type Candidate = { id: string; startedAt: string; endedAt: string }
export type CurrentStop = { machineStopId: string | null; startedAt: string | null }
export type TimelineStop = { id: string; line: Line; reason: Reason | null; startedAt: string; endedAt: string }
export type Timeline = { from: string; to: string; stops: TimelineStop[]; limitReached: boolean }
export type OpenStop = { line: Line; startedAt: string }
export type DemoState = { line: Line; stopped: boolean; since: string }

/** A problem with a text that can be shown to people. */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number | null,
    readonly code: string | null = null,
  ) {
    super(message)
  }
}

const TIMEOUT = 20_000

/** One request. Throws only if there was no answer at all. */
export async function request(method: string, path: string, body?: unknown, freshSignIn = false): Promise<Response> {
  return fetch(path, {
    method,
    headers: {
      Authorization: `Bearer ${await token(freshSignIn)}`,
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
    },
    body: body === undefined ? null : JSON.stringify(body),
    signal: AbortSignal.timeout(TIMEOUT),
  })
}

/** The server's explanation, or null if it gave none we understand. */
export async function problem(response: Response): Promise<{ detail: string; code: string } | null> {
  const body: unknown = await response.json().catch(() => null)
  if (typeof body !== 'object' || body === null || !('detail' in body) || !('code' in body)) return null
  return typeof body.detail === 'string' && typeof body.code === 'string'
    ? { detail: body.detail, code: body.code }
    : null
}

/** One request for the screens that need a connection. */
export async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  let response: Response
  try {
    response = await request(method, path, body)
    if (response.status === 401) response = await request(method, path, body, true)
  } catch {
    throw new ApiError("The server can't be reached. Check the connection and try again.", null)
  }
  if (response.ok) return (await response.json()) as T

  const reason = await problem(response)
  const fallback =
    response.status === 401 ? 'Your sign-in has ended. Sign out and sign in again.'
    : response.status === 403 ? "Your account isn't allowed to do this."
    : response.status === 429 ? 'Too many requests. Wait a minute, then try again.'
    : 'The server had a problem. Try again in a moment.'
  throw new ApiError(reason?.detail ?? fallback, response.status, reason?.code)
}
