import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import type { UnsentStop } from './stop-queue'
import { UnsentStops } from './UnsentStops'

// The component only needs the type, not the real queue with its sign-in.
vi.mock('./stop-queue', () => ({}))
afterEach(cleanup)

function item(changes: Partial<UnsentStop> = {}): UnsentStop {
  return {
    id: 'a', owner: 'me', state: 'waiting', attempts: 0, nextTryAt: 0,
    data: { line: 'FILLING_1', startedAt: '2027-01-04T09:00:00.000Z', endedAt: '2027-01-04T09:12:00.000Z', reason: 'CLEANING', machineStopId: null },
    ...changes,
  }
}

function show(items: UnsentStop[]) {
  const onRetry = vi.fn()
  const onDiscard = vi.fn()
  render(<UnsentStops items={items} uid="me" onRetry={onRetry} onDiscard={onDiscard} />)
  return { onRetry, onDiscard }
}

test('says when nothing is left to send', () => {
  show([])
  expect(screen.getByRole('heading').textContent).toBe('Everything is sent')
})

test('shows what is waiting, in factory time', async () => {
  const { onRetry } = show([item()])
  expect(screen.getByRole('heading').textContent).toBe('1 not sent')
  expect(screen.getByText('Filling line 1, 10:00 to 10:12, 12 min')).toBeTruthy()
  await userEvent.click(screen.getByRole('button', { name: 'Send now' }))
  expect(onRetry).toHaveBeenCalledWith()
})

test('explains a refusal and asks before deleting', async () => {
  const { onRetry, onDiscard } = show([item({ state: 'needs-attention', refusal: "A stop can't be longer than 12 hours." })])
  expect(screen.getByText(/can't be longer than 12 hours/)).toBeTruthy()
  await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(onRetry).toHaveBeenCalledWith('a')
  await userEvent.click(screen.getByRole('button', { name: 'Delete' }))
  expect(onDiscard).not.toHaveBeenCalled()
  await userEvent.click(screen.getByRole('button', { name: 'Delete' }))
  expect(onDiscard).toHaveBeenCalledWith('a')
})

test("mentions another person's stops without showing them", () => {
  show([item({ owner: 'someone' })])
  expect(screen.getByText(/1 stop from someone else/)).toBeTruthy()
  expect(screen.queryByText('Cleaning')).toBeNull()
})
