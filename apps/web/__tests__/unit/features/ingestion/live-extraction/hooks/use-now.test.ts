import { act, renderHook } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useNow } from '@/features/ingestion/live-extraction/hooks/use-now'

afterEach(() => {
  vi.useRealTimers()
})

describe('useNow', () => {
  it('moves on at each tick and stops once unmounted', () => {
    vi.useFakeTimers({ now: Date.parse('2026-12-04T12:00:00Z') })
    const { result, unmount } = renderHook(() => useNow(1_000))
    const start = result.current

    act(() => {
      vi.advanceTimersByTime(1_000)
    })
    expect(result.current).toBe(start + 1_000)

    unmount()
    expect(vi.getTimerCount()).toBe(0)
  })
})
