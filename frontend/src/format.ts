// The factory's time, wherever the page is opened.
const timeZone = 'Europe/Berlin'
const clock = new Intl.DateTimeFormat('en-GB', { timeZone, hour: '2-digit', minute: '2-digit' })
const day = new Intl.DateTimeFormat('en-GB', { timeZone, weekday: 'short', day: 'numeric', month: 'short' })
const plainDay = new Intl.DateTimeFormat('en-GB', { timeZone: 'UTC', day: 'numeric', month: 'short' })
const isoDay = new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' })

export const formatTime = (time: string | number) => clock.format(new Date(time))
export const formatDay = (time: string | number) => day.format(new Date(time))
/** For dates without a time, like 2027-01-04. */
export const formatDate = (date: string) => plainDay.format(new Date(`${date}T00:00:00Z`))
/** The factory's day, as 2027-01-04. */
export const factoryDay = (time: string | number) => isoDay.format(new Date(time))
/** Minutes since midnight on the factory's clock. */
export const minuteOfDay = (time: string | number) => {
  const [hours, minutes] = formatTime(time).split(':').map(Number) as [number, number]
  return hours * 60 + minutes
}
/** Today plus some days, as 2027-01-04. */
export const factoryDate = (plusDays = 0) => isoDay.format(Date.now() + plusDays * 86_400_000)

export const minutesBetween = (start: string, end: string) => Math.round((Date.parse(end) - Date.parse(start)) / 60_000)

export function formatMinutes(minutes: number): string {
  if (minutes < 1) return 'under 1 min'
  // The special spaces keep "3 h 2 min" together at the end of a line.
  if (minutes < 60) return `${minutes}\u00a0min`
  const rest = minutes % 60
  return `${Math.floor(minutes / 60)}\u00a0h${rest ? `\u00a0${rest}\u00a0min` : ''}`
}

/** A running clock: 4:07 or 1:04:07. */
export function formatElapsed(milliseconds: number): string {
  const total = Math.max(0, Math.floor(milliseconds / 1000))
  const two = (value: number) => String(value).padStart(2, '0')
  const hours = Math.floor(total / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  return hours ? `${hours}:${two(minutes)}:${two(total % 60)}` : `${minutes}:${two(total % 60)}`
}

export const count = (number: number, one: string, many = `${one}s`) => `${number} ${number === 1 ? one : many}`
