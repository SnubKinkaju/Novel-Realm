import { renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { usePositionSaving } from '@/features/reading/reader/position/hooks/use-position-saving'

beforeEach(() => {
  vi.useFakeTimers()
  vi.spyOn(document.documentElement, 'scrollHeight', 'get').mockReturnValue(3000)
  vi.spyOn(window, 'innerHeight', 'get').mockReturnValue(1000)
  vi.spyOn(window, 'scrollY', 'get').mockReturnValue(1000)
})

afterEach(() => {
  vi.useRealTimers()
  vi.restoreAllMocks()
})

describe('usePositionSaving', () => {
  it('saves the position once the reader stops scrolling', () => {
    const savePosition = vi.fn()

    renderHook(() => {
      usePositionSaving(4, true, savePosition)
    })
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(500)
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(800)

    expect(savePosition).toHaveBeenCalledExactlyOnceWith(4, 50)
  })

  it('saves nothing while no chapter is shown', () => {
    const savePosition = vi.fn()

    renderHook(() => {
      usePositionSaving(4, false, savePosition)
    })
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(1000)

    expect(savePosition).not.toHaveBeenCalled()
  })
})
