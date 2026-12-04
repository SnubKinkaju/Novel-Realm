import { useCallback, useState, useSyncExternalStore } from 'react'

// Sub-pixel scroll positions never quite reach the edges.
const EDGE_TOLERANCE_PX = 4

/**
 * Whether a horizontal scroller can still scroll back and forth, followed through its scroll and the window's size.
 * The scroller is the element given to the returned ref.
 */
export function useScrollEdges() {
  const [scroller, setScroller] = useState<HTMLElement | null>(null)

  const subscribe = useCallback(
    (notify: () => void) => {
      scroller?.addEventListener('scroll', notify, { passive: true })
      window.addEventListener('resize', notify)

      return () => {
        scroller?.removeEventListener('scroll', notify)
        window.removeEventListener('resize', notify)
      }
    },
    [scroller],
  )

  const canPrevious = useSyncExternalStore(subscribe, () => (scroller?.scrollLeft ?? 0) > EDGE_TOLERANCE_PX)
  const canNext = useSyncExternalStore(
    subscribe,
    () => scroller !== null && scroller.scrollLeft + scroller.clientWidth < scroller.scrollWidth - EDGE_TOLERANCE_PX,
  )

  return { scroller, scrollerRef: setScroller, canPrevious, canNext }
}
