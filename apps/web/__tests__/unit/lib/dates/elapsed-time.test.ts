import { describe, expect, it } from 'vitest'
import { formatElapsedTime } from '@/lib/dates/elapsed-time'

const START = '2026-12-04T12:00:00Z'
const after = (seconds: number) => Date.parse(START) + seconds * 1_000

describe('formatElapsedTime', () => {
  it('counts in seconds, then minutes and seconds, then hours and minutes', () => {
    expect(formatElapsedTime(START, after(42))).toBe('42s')
    expect(formatElapsedTime(START, after(185))).toBe('3m 5s')
    expect(formatElapsedTime(START, after(2 * 3_600 + 14 * 60 + 30))).toBe('2h 14m')
  })

  it('never counts below zero when the clock lags behind the API', () => {
    expect(formatElapsedTime(START, after(-3))).toBe('0s')
  })
})
