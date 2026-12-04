import { useEffect } from 'react'
import { useNavigate } from 'react-router'

const TYPING_TAGS = new Set(['INPUT', 'TEXTAREA', 'SELECT'])

interface ArrowTargets {
  /** The path the left arrow opens, or null for none. */
  previous: string | null
  next: string | null
  /** Off while a panel takes the keyboard. */
  enabled: boolean
}

function isTyping(target: EventTarget | null): boolean {
  return target instanceof HTMLElement && (TYPING_TAGS.has(target.tagName) || target.isContentEditable)
}

function targetOf(key: string, previous: string | null, next: string | null): string | null {
  if (key === 'ArrowLeft') return previous

  if (key === 'ArrowRight') return next

  return null
}

/** The left and right arrows open the previous and the next chapter, unless the reader is typing. */
export function useArrowKeyNavigation({ previous, next, enabled }: ArrowTargets): void {
  const navigate = useNavigate()

  useEffect(() => {
    if (!enabled) return undefined

    function openNeighbour(event: KeyboardEvent) {
      if (isTyping(event.target)) return

      const target = targetOf(event.key, previous, next)

      if (target !== null) void navigate(target)
    }

    document.addEventListener('keydown', openNeighbour)

    return () => {
      document.removeEventListener('keydown', openNeighbour)
    }
  }, [enabled, previous, next, navigate])
}
