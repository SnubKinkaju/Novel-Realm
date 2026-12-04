import { describe, expect, it } from 'vitest'
import { formatDateAndTime, formatLongDate, formatMonthAndYear, formatShortDate } from '@/lib/dates/calendar-dates'

// Noon UTC: the same calendar day in every time zone a test machine may run in.
const NOON = '2026-12-04T12:00:00Z'

describe('calendar dates', () => {
  it('writes the dates in French', () => {
    expect(formatLongDate(NOON)).toBe('4 décembre 2026')
    expect(formatShortDate(NOON)).toBe('4 déc. 2026')
    expect(formatMonthAndYear(NOON)).toBe('décembre 2026')
  })

  it('adds the time to the date', () => {
    expect(formatDateAndTime(NOON)).toMatch(/^4 déc\. 2026.* \d{2}:\d{2}$/)
  })
})
