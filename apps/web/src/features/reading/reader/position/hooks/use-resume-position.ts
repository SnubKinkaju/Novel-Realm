import { useEffect, useRef } from 'react'
import { scrollableHeight } from '../lib/scroll-position.helpers'

const FINISHED = 100

/**
 * Scrolls back to where the reader left the chapter, once per chapter, as soon as the text and the saved position have
 * both loaded. A chapter not started or finished opens at its top.
 */
export function useResumePosition(chapterId: number, savedPercent: number, ready: boolean): void {
  const restoredChapter = useRef<number | null>(null)

  useEffect(() => {
    if (!ready || restoredChapter.current === chapterId) return

    restoredChapter.current = chapterId

    // Scrolled even to the top: a chapter from the cache replaces the previous one at once, keeping its scroll offset.
    if (savedPercent <= 0 || savedPercent >= FINISHED) {
      window.scrollTo({ top: 0 })

      return
    }

    // After the frame that lays the text out: before it, the page is not tall enough to scroll that far.
    requestAnimationFrame(() => {
      const height = scrollableHeight()

      if (height > 0) window.scrollTo({ top: (savedPercent / FINISHED) * height })
    })
  }, [ready, chapterId, savedPercent])
}
