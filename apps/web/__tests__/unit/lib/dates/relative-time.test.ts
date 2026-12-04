import { describe, expect, it } from 'vitest'
import { formatRelativeTime } from '@/lib/dates/relative-time'

const NOW = Date.parse('2026-12-04T12:00:00Z')
const ago = (milliseconds: number) => new Date(NOW - milliseconds).toISOString()
const MINUTE = 60_000
const HOUR = 60 * MINUTE
const DAY = 24 * HOUR

describe('formatRelativeTime', () => {
  it('rounds to the largest unit that fits', () => {
    expect(formatRelativeTime(ago(5 * MINUTE), NOW)).toBe('il y a 5 minutes')
    expect(formatRelativeTime(ago(3 * HOUR), NOW)).toBe('il y a 3 heures')
    expect(formatRelativeTime(ago(DAY), NOW)).toBe('hier')
    expect(formatRelativeTime(ago(60 * DAY), NOW)).toBe('il y a 2 mois')
    expect(formatRelativeTime(ago(400 * DAY), NOW)).toBe('l’année dernière')
  })

  it('speaks of the current minute for an instant that just passed', () => {
    expect(formatRelativeTime(ago(0), NOW)).toBe('cette minute-ci')
  })
})
