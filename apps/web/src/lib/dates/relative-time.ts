const RELATIVE = new Intl.RelativeTimeFormat('fr-FR', { numeric: 'auto' })

const MILLISECONDS_PER_MINUTE = 60_000
const MINUTES_PER_HOUR = 60
const HOURS_PER_DAY = 24

// A month counts 30 days, but the days run up to 30 before the months take over.
const DAYS_PER_MONTH = 30
const DAYS_BEFORE_MONTHS = 31
const MONTHS_PER_YEAR = 12

/** « il y a 3 heures », « hier », « il y a 2 mois »: how long ago an instant was, rounded to its largest unit. */
export function formatRelativeTime(iso: string, now: number = Date.now()): string {
  const minutes = Math.round((now - new Date(iso).getTime()) / MILLISECONDS_PER_MINUTE)

  if (minutes < MINUTES_PER_HOUR) return RELATIVE.format(-minutes, 'minute')
  const hours = Math.round(minutes / MINUTES_PER_HOUR)

  if (hours < HOURS_PER_DAY) return RELATIVE.format(-hours, 'hour')
  const days = Math.round(hours / HOURS_PER_DAY)

  if (days < DAYS_BEFORE_MONTHS) return RELATIVE.format(-days, 'day')
  const months = Math.round(days / DAYS_PER_MONTH)

  if (months < MONTHS_PER_YEAR) return RELATIVE.format(-months, 'month')

  return RELATIVE.format(-Math.round(months / MONTHS_PER_YEAR), 'year')
}
