import { renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useResumePosition } from '@/features/reading/reader/position/hooks/use-resume-position'

const text = { current: document.createElement('div') }

let scrollTo = vi.spyOn(window, 'scrollTo')

beforeEach(() => {
  vi.spyOn(text.current, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 100, 3000))
  vi.spyOn(window, 'innerHeight', 'get').mockReturnValue(1000)
  vi.spyOn(window, 'requestAnimationFrame').mockImplementation((callback) => {
    callback(0)

    return 1
  })
  scrollTo = vi.spyOn(window, 'scrollTo')
})

afterEach(() => {
  vi.restoreAllMocks()
})

describe('useResumePosition', () => {
  it('scrolls back to the saved position once both have loaded, and only once per chapter', () => {
    const { rerender } = renderHook(
      ({ ready, percent }) => {
        useResumePosition(4, percent, ready, text)
      },
      { initialProps: { ready: false, percent: 0 } },
    )

    expect(scrollTo).not.toHaveBeenCalled()
    rerender({ ready: true, percent: 25 })
    rerender({ ready: true, percent: 60 })

    expect(scrollTo).toHaveBeenCalledExactlyOnceWith({ top: 500 })
  })

  it('opens a chapter not started or finished at its top', () => {
    renderHook(() => {
      useResumePosition(4, 100, true, text)
    })

    expect(scrollTo).toHaveBeenCalledExactlyOnceWith({ top: 0 })
  })

  it('brings the reader back to the top when a cached chapter not started replaces one scrolled down', () => {
    const { rerender } = renderHook(
      ({ chapterId, percent }) => {
        useResumePosition(chapterId, percent, true, text)
      },
      { initialProps: { chapterId: 4, percent: 60 } },
    )

    rerender({ chapterId: 5, percent: 0 })

    expect(scrollTo).toHaveBeenLastCalledWith({ top: 0 })
    expect(scrollTo).toHaveBeenCalledTimes(2)
  })
})
