import { renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { usePositionSaving } from '@/features/reading/reader/position/hooks/use-position-saving'

const text = { current: document.createElement('div') }

beforeEach(() => {
  vi.useFakeTimers()
  vi.spyOn(text.current, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 100, 2000))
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
      usePositionSaving({ chapterId: 4, ready: true, text, save: savePosition, event: vi.fn() })
    })
    window.dispatchEvent(new Event('wheel'))
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(500)
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(800)

    expect(savePosition).toHaveBeenCalledExactlyOnceWith(4, 50)
  })

  it('saves nothing while no chapter is shown', () => {
    const savePosition = vi.fn()

    renderHook(() => {
      usePositionSaving({ chapterId: 4, ready: false, text, save: savePosition, event: vi.fn() })
    })
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(1000)

    expect(savePosition).not.toHaveBeenCalled()
  })

  it('finishes at the end of the text only after reader input', () => {
    const event = vi.fn<(request: { chapterId: number; finish: boolean }, feedback?: { onError: () => void }) => void>()

    vi.spyOn(text.current, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 100, 1000))
    renderHook(() => usePositionSaving({ chapterId: 4, ready: true, text, save: vi.fn(), event }))
    window.dispatchEvent(new Event('scroll'))
    expect(event.mock.calls).toEqual([[{ chapterId: 4, finish: false }]])

    window.dispatchEvent(new Event('wheel'))
    window.dispatchEvent(new Event('scroll'))
    window.dispatchEvent(new Event('scroll'))
    expect(event.mock.calls.map(([request]) => request)).toEqual([
      { chapterId: 4, finish: false },
      { chapterId: 4, finish: true },
    ])

    event.mock.lastCall?.[1]?.onError()
    window.dispatchEvent(new Event('scroll'))
    expect(event).toHaveBeenCalledTimes(3)
  })

  it('flushes the last partial position when leaving during the debounce', () => {
    const save = vi.fn()
    const { unmount } = renderHook(() => usePositionSaving({ chapterId: 4, ready: true, text, save, event: vi.fn() }))

    window.dispatchEvent(new Event('wheel'))
    window.dispatchEvent(new Event('scroll'))
    unmount()

    expect(save).toHaveBeenCalledExactlyOnceWith(4, 50)
  })
})
