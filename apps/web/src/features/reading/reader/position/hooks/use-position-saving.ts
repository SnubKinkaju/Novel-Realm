import { useEffect } from 'react'
import { scrolledPercent } from '../lib/scroll-position.helpers'

// Scrolling fires in bursts: the position is saved once the reader has stopped for this long.
const SAVE_DELAY_MS = 800

/** Saves how far the reader scrolled into the chapter, while it is shown. */
export function usePositionSaving(chapterId: number, shown: boolean, savePosition: (chapterId: number, percent: number) => void): void {
  useEffect(() => {
    if (!shown) return undefined

    let timer: ReturnType<typeof setTimeout> | undefined

    function saveOnceStill() {
      clearTimeout(timer)
      timer = setTimeout(() => {
        savePosition(chapterId, Math.round(scrolledPercent()))
      }, SAVE_DELAY_MS)
    }

    window.addEventListener('scroll', saveOnceStill, { passive: true })

    return () => {
      clearTimeout(timer)
      window.removeEventListener('scroll', saveOnceStill)
    }
  }, [shown, chapterId, savePosition])
}
