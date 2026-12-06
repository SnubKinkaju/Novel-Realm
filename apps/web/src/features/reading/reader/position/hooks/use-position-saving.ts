import { useCallback, useEffect, useRef, type RefObject } from 'react'
import { scrollableHeight, scrolledPercent } from '../lib/scroll-position.helpers'

const SAVE_DELAY_MS = 800
const LAST_PARTIAL = 99
const SCROLL_KEYS = new Set(['ArrowUp', 'ArrowDown', 'PageUp', 'PageDown', ' ', 'Home', 'End'])

interface ReadingPosition {
  chapterId: number
  ready: boolean
  text: RefObject<HTMLDivElement | null>
  save: (id: number, percent: number) => void
  event: (event: { chapterId: number; finish: boolean }, feedback?: { onError: () => void }) => void
}

function listen(userScroll: () => void, moved: () => void, flush: () => void) {
  function keyScroll(input: KeyboardEvent) {
    if (SCROLL_KEYS.has(input.key)) userScroll()
  }

  window.addEventListener('wheel', userScroll, { passive: true })
  window.addEventListener('touchmove', userScroll, { passive: true })
  window.addEventListener('pointerdown', userScroll)
  window.addEventListener('keydown', keyScroll)
  window.addEventListener('scroll', moved, { passive: true })
  window.addEventListener('pagehide', flush)

  return () => {
    window.removeEventListener('wheel', userScroll)
    window.removeEventListener('touchmove', userScroll)
    window.removeEventListener('pointerdown', userScroll)
    window.removeEventListener('keydown', keyScroll)
    window.removeEventListener('scroll', moved)
    window.removeEventListener('pagehide', flush)
  }
}

function useReaderOpening(chapterId: number, ready: boolean, event: ReadingPosition['event']) {
  useEffect(() => {
    if (!ready) return undefined

    function open() {
      if (document.visibilityState !== 'visible') return
      document.removeEventListener('visibilitychange', open)
      event({ chapterId, finish: false })
    }

    document.addEventListener('visibilitychange', open)
    open()

    return () => {
      document.removeEventListener('visibilitychange', open)
    }
  }, [chapterId, ready, event])
}

export function usePositionSaving({ chapterId, ready, text, save, event }: ReadingPosition) {
  useReaderOpening(chapterId, ready, event)
  const finished = useRef<number | null>(null)
  const finish = useCallback(() => {
    if (finished.current === chapterId) return
    finished.current = chapterId
    event(
      { chapterId, finish: true },
      {
        onError: () => {
          if (finished.current === chapterId) finished.current = null
        },
      },
    )
  }, [chapterId, event])

  useEffect(() => {
    if (!ready) return undefined

    finished.current = null
    let timer: ReturnType<typeof setTimeout> | undefined
    let pending: number | null = null
    let moving = false

    function flush() {
      if (pending !== null && finished.current !== chapterId) save(chapterId, pending)
      pending = null
    }

    function userScroll() {
      moving = true
    }

    function moved() {
      if (!moving || finished.current === chapterId || text.current === null) return
      clearTimeout(timer)
      const height = scrollableHeight(text.current)

      if (height > 0 && window.scrollY >= height) {
        finish()
      } else if (height > 0) {
        pending = Math.min(LAST_PARTIAL, Math.round(scrolledPercent(text.current)))
        timer = setTimeout(flush, SAVE_DELAY_MS)
      }
    }

    const stop = listen(userScroll, moved, flush)

    return () => {
      clearTimeout(timer)
      flush()
      stop()
    }
  }, [chapterId, ready, save, event, finish, text])

  return finish
}
