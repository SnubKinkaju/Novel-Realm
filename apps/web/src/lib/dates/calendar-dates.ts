// Dates are shown in French, the language of the product, in the reader's own time zone.
const LOCALE = 'fr-FR'

const LONG_DATE = new Intl.DateTimeFormat(LOCALE, { day: 'numeric', month: 'long', year: 'numeric' })
const SHORT_DATE = new Intl.DateTimeFormat(LOCALE, { day: 'numeric', month: 'short', year: 'numeric' })
const MONTH_AND_YEAR = new Intl.DateTimeFormat(LOCALE, { month: 'long', year: 'numeric' })
const DATE_AND_TIME = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'medium', timeStyle: 'short' })

/** « 4 décembre 2026 » */
export function formatLongDate(iso: string): string {
  return LONG_DATE.format(new Date(iso))
}

/** « 4 déc. 2026 » */
export function formatShortDate(iso: string): string {
  return SHORT_DATE.format(new Date(iso))
}

/** « décembre 2026 » */
export function formatMonthAndYear(iso: string): string {
  return MONTH_AND_YEAR.format(new Date(iso))
}

/** « 4 déc. 2026, 14:05 » */
export function formatDateAndTime(iso: string): string {
  return DATE_AND_TIME.format(new Date(iso))
}
