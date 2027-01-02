import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { CauseList } from './CausesPage'
import { ImpactBars } from './FollowUpsPage'

vi.mock('../auth', () => ({}))
afterEach(cleanup)

const details = {
  line: '' as const,
  followUps: [],
  timeline: {
    from: '2026-12-22', to: '2027-01-04', limitReached: false,
    stops: [{ id: 'a', line: 'PACKING_2' as const, reason: 'CLEANING' as const, startedAt: '2027-01-04T09:00:00Z', endedAt: '2027-01-04T10:15:00Z' }],
  },
}
const causes = {
  from: '2026-12-29', to: '2027-01-04', limitReached: false,
  causes: [{ reason: 'CLEANING' as const, minutes: 75, stops: 2 }, { reason: null, minutes: 5, stops: 1 }],
}

test('names the biggest cause and the total', () => {
  render(<CauseList details={details} data={causes} />)
  expect(document.querySelector('.lead')!.textContent!.replaceAll('\u00a0', ' ')).toBe('1 h 20 min lost from 29 Dec to 4 Jan. Cleaning cost the most.')
  expect(screen.getByRole('button', { name: /No reason given/ })).toBeTruthy()
})

test('offers a follow-up on the only line it fits, and never without a reason', async () => {
  const onAssign = vi.fn()
  const { unmount } = render(<CauseList details={details} data={causes} />)
  expect(screen.queryByRole('button', { name: /^Assign/ })).toBeNull()
  unmount()
  render(<CauseList details={details} data={causes} onAssign={onAssign} />)
  expect(screen.getByText('4 Jan: 1 h 15 min lost')).toBeTruthy()
  await userEvent.click(screen.getByRole('button', { name: /^Assign/ }))
  expect(onAssign).toHaveBeenCalledWith('CLEANING', 'PACKING_2')
  await userEvent.click(screen.getByRole('button', { name: /No reason given/ }))
  // The row that closes is still there for a moment.
  await waitFor(() => expect(screen.queryByRole('button', { name: /^Assign/ })).toBeNull())
})

test('says when totals are incomplete or empty', () => {
  const { unmount } = render(<CauseList details={details} data={{ ...causes, limitReached: true }} />)
  expect(screen.getByText(/totals are too low/)).toBeTruthy()
  unmount()
  render(<CauseList details={details} data={{ ...causes, causes: [] }} />)
  expect(screen.getByText(/No stops from/)).toBeTruthy()
})

test('does not compare before enough days have passed', () => {
  const { unmount } = render(<ImpactBars impact={{ minutesBefore: 30, minutesAfter: null, readyOn: '2027-01-12' }} />)
  expect(screen.getByText(/Not enough days yet.*12 Jan/)).toBeTruthy()
  unmount()
  render(<ImpactBars impact={{ minutesBefore: 30, minutesAfter: 0, readyOn: '2027-01-12' }} />)
  expect(screen.getByText('nothing lost')).toBeTruthy()
  expect(screen.getByText(/doesn't prove/)).toBeTruthy()
})
