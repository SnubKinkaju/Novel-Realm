import { useEffect, useState } from 'react'
import { scrolledPercent } from '../../position/lib/scroll-position.helpers'

// Below this offset the header always shows; past it, scrolling down by more than the tolerance hides it and scrolling
// up by as much brings it back, so that a trembling finger does not make it flicker.
const HEADER_PINNED_ABOVE_PX = 80
const HEADER_TOLERANCE_PX = 6
const BACK_TO_TOP_BELOW_PX = 500

interface ScrollChrome {
  /** How far the reader scrolled, from 0 to 100. */
  progress: number
  headerHidden: boolean
  showBackToTop: boolean
}

function headerHiddenAfter(hidden: boolean, offset: number, previousOffset: number): boolean {
  if (offset < HEADER_PINNED_ABOVE_PX) return false

  if (offset > previousOffset + HEADER_TOLERANCE_PX) return true

  if (offset < previousOffset - HEADER_TOLERANCE_PX) return false

  return hidden
}

/**
 * The parts of the page that follow the scroll: the progress rail, the header that hides while reading down, and the
 * back-to-top button. Measured again whenever `content` changes, since a new text changes the page's height.
 */
export function useScrollChrome(content: string): ScrollChrome {
  const [chrome, setChrome] = useState<ScrollChrome>({ progress: 0, headerHidden: false, showBackToTop: false })

  useEffect(() => {
    let frame = 0
    let previousOffset = window.scrollY

    function measure() {
      const offset = window.scrollY
      const lastOffset = previousOffset

      frame = 0
      previousOffset = offset
      setChrome((current) => ({
        progress: scrolledPercent(),
        headerHidden: headerHiddenAfter(current.headerHidden, offset, lastOffset),
        showBackToTop: offset > BACK_TO_TOP_BELOW_PX,
      }))
    }

    function measureNextFrame() {
      if (frame === 0) frame = requestAnimationFrame(measure)
    }

    window.addEventListener('scroll', measureNextFrame, { passive: true })
    measureNextFrame()

    return () => {
      window.removeEventListener('scroll', measureNextFrame)

      if (frame !== 0) cancelAnimationFrame(frame)
    }
  }, [content])

  return chrome
}
