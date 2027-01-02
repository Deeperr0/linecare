import { expect, test } from 'vitest'
import type { TimelineStop } from '../api'
import { daysBetween, hoursToShow, minutesLost, onDay, placeOnDay, splitWeeks } from './timeline'

const stop = (startedAt: string, endedAt: string): TimelineStop => ({ id: startedAt, line: 'FILLING_1', reason: 'CLEANING', startedAt, endedAt })

test('rounds only the total', () => {
  const short = stop('2027-01-04T09:00:00Z', '2027-01-04T09:00:20Z')
  expect(minutesLost([short, short, short])).toBe(1)
})

test('puts a stop on the day the factory had, not the day in London', () => {
  const late = stop('2027-01-04T23:30:00Z', '2027-01-04T23:40:00Z')
  expect(onDay([late], '2027-01-05')).toHaveLength(1)
  expect(onDay([late], '2027-01-04')).toHaveLength(0)
  expect(placeOnDay(late.startedAt, late.endedAt)).toEqual({ start: 30, end: 40 })
})

test('cuts a stop off at midnight', () => {
  expect(placeOnDay('2027-01-04T22:30:00Z', '2027-01-05T00:30:00Z')).toEqual({ start: 23 * 60 + 30, end: 24 * 60 })
})

test('compares today only with the same part of the earlier day', () => {
  const now = Date.parse('2027-01-14T10:00:00Z')
  const morning = stop('2027-01-07T08:00:00Z', '2027-01-07T08:10:00Z')
  const evening = stop('2027-01-07T18:00:00Z', '2027-01-07T18:10:00Z')
  const firstOfThisWeek = stop('2027-01-08T06:00:00Z', '2027-01-08T06:10:00Z')
  expect(splitWeeks([morning, evening, firstOfThisWeek], '2027-01-14', now)).toEqual({ thisWeek: [firstOfThisWeek], weekBefore: [morning] })
})

test('lists every day once, also when the clocks change', () => {
  expect(daysBetween('2027-03-27', '2027-03-29')).toEqual(['2027-03-27', '2027-03-28', '2027-03-29'])
})

test('shows more hours only if it needs them', () => {
  expect(hoursToShow([])).toEqual({ first: 6, last: 22 })
  expect(hoursToShow([{ start: 200, end: 1400 }])).toEqual({ first: 3, last: 24 })
})
