import { useEffect, useRef } from 'react'
import { LOAD_AHEAD_MARGIN } from '../constants/explorer.constants'

interface SentinelOptions {
  /** Whether nearing the end loads more: false once everything is loaded, or while a failed page waits for a retry. */
  armed: boolean
  loading: boolean
  loadMore: () => void
}

/**
 * Infinite scrolling: the next page loads as soon as the element this ref marks nears the viewport. The observer is
 * set again after each page, so that pages keep chaining while the marker stays in view.
 */
export function useLoadMoreSentinel({ armed, loading, loadMore }: SentinelOptions) {
  const sentinelRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const sentinel = sentinelRef.current

    if (sentinel === null || !armed || loading) return undefined
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0]?.isIntersecting === true) loadMore()
      },
      { rootMargin: LOAD_AHEAD_MARGIN },
    )

    observer.observe(sentinel)

    return () => {
      observer.disconnect()
    }
  }, [armed, loading, loadMore])

  return sentinelRef
}
