import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useScrollChrome } from '@/features/reading/reader/chrome/hooks/use-scroll-chrome'

let offset = 0

function scrollTo(next: number) {
  offset = next
  act(() => {
    window.dispatchEvent(new Event('scroll'))
  })
}

beforeEach(() => {
  offset = 0
  vi.spyOn(document.documentElement, 'scrollHeight', 'get').mockReturnValue(3000)
  vi.spyOn(window, 'innerHeight', 'get').mockReturnValue(1000)
  vi.spyOn(window, 'scrollY', 'get').mockImplementation(() => offset)
  vi.spyOn(window, 'requestAnimationFrame').mockImplementation((callback) => {
    callback(0)

    return 0
  })
})

afterEach(() => {
  vi.restoreAllMocks()
})

describe('useScrollChrome', () => {
  it('follows the progress and offers the way back to the top far enough down', () => {
    const { result } = renderHook(() => useScrollChrome('text'))

    scrollTo(1000)

    expect(result.current.progress).toBe(50)
    expect(result.current.showBackToTop).toBe(true)
  })

  it('hides the header while reading down and shows it again when scrolling up', () => {
    const { result } = renderHook(() => useScrollChrome('text'))

    scrollTo(300)
    expect(result.current.headerHidden).toBe(true)
    scrollTo(297)
    expect(result.current.headerHidden).toBe(true)
    scrollTo(200)
    expect(result.current.headerHidden).toBe(false)
    scrollTo(400)
    scrollTo(50)
    expect(result.current.headerHidden).toBe(false)
  })
})
