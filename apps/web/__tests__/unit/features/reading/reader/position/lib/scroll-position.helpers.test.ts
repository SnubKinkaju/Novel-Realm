import { afterEach, describe, expect, it, vi } from 'vitest'
import { scrollableHeight, scrolledPercent } from '@/features/reading/reader/position/lib/scroll-position.helpers'

function layOut(pageHeight: number, offset: number) {
  vi.spyOn(document.documentElement, 'scrollHeight', 'get').mockReturnValue(pageHeight)
  vi.spyOn(window, 'innerHeight', 'get').mockReturnValue(1000)
  vi.spyOn(window, 'scrollY', 'get').mockReturnValue(offset)
}

afterEach(() => {
  vi.restoreAllMocks()
})

describe('scroll position helpers', () => {
  it('measures how far the reader scrolled into the page', () => {
    layOut(3000, 500)

    expect(scrollableHeight()).toBe(2000)
    expect(scrolledPercent()).toBe(25)
  })

  it('reads a page that fits the window as not scrolled', () => {
    layOut(800, 0)

    expect(scrolledPercent()).toBe(0)
  })
})
