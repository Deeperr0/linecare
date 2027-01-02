import type { TimelineStop } from '../api'
import { factoryDay, minuteOfDay } from '../format'

const DAY = 86_400_000

/** Adds up first and rounds last, like the server, so both show the same totals. */
export const minutesLost = (stops: readonly TimelineStop[]) =>
  Math.round(stops.reduce((sum, stop) => sum + Date.parse(stop.endedAt) - Date.parse(stop.startedAt), 0) / 60_000)

/** A stop belongs to the day it started. */
export const onDay = (stops: readonly TimelineStop[], day: string) => stops.filter((stop) => factoryDay(stop.startedAt) === day)

/** Every day from the first to the last, as 2027-01-04. */
export function daysBetween(from: string, to: string): string[] {
  const days: string[] = []
  for (let day = Date.parse(from); day <= Date.parse(to); day += DAY) days.push(new Date(day).toISOString().slice(0, 10))
  return days
}

/**
 * The last 7 days and the 7 before. Today isn't over yet, so the earlier week also ends at this
 * time of day. Otherwise every morning would look like an improvement.
 */
export function splitWeeks(stops: readonly TimelineStop[], today: string, now: number) {
  const firstDay = new Date(Date.parse(today) - 6 * DAY).toISOString().slice(0, 10)
  return {
    thisWeek: stops.filter((stop) => factoryDay(stop.startedAt) >= firstDay),
    weekBefore: stops.filter((stop) => factoryDay(stop.startedAt) < firstDay && Date.parse(stop.startedAt) <= now - 7 * DAY),
  }
}

/** Where a stop sits on its day, in minutes since midnight. After midnight it is cut off. */
export function placeOnDay(startedAt: string, endedAt: string | number) {
  const sameDay = factoryDay(startedAt) === factoryDay(endedAt)
  return { start: minuteOfDay(startedAt), end: sameDay ? minuteOfDay(endedAt) : 24 * 60 }
}

/** The hours to draw: 6 to 22, or more if something happened earlier or later. */
export function hoursToShow(places: readonly { start: number; end: number }[]) {
  return {
    first: Math.min(6, ...places.map((place) => Math.floor(place.start / 60))),
    last: Math.max(22, ...places.map((place) => Math.ceil(place.end / 60))),
  }
}
