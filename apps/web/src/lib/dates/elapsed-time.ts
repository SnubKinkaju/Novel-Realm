const MILLISECONDS_PER_SECOND = 1_000
const SECONDS_PER_MINUTE = 60
const MINUTES_PER_HOUR = 60

/** « 42s », « 3m 5s », « 2h 14m »: the time since an instant, in its two largest units. */
export function formatElapsedTime(fromIso: string, now: number): string {
  const seconds = Math.max(0, Math.floor((now - new Date(fromIso).getTime()) / MILLISECONDS_PER_SECOND))

  if (seconds < SECONDS_PER_MINUTE) return `${String(seconds)}s`
  const minutes = Math.floor(seconds / SECONDS_PER_MINUTE)

  if (minutes < MINUTES_PER_HOUR) return `${String(minutes)}m ${String(seconds % SECONDS_PER_MINUTE)}s`

  return `${String(Math.floor(minutes / MINUTES_PER_HOUR))}h ${String(minutes % MINUTES_PER_HOUR)}m`
}
