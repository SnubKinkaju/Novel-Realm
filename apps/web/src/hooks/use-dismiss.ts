import { useEffect, type RefObject } from 'react'

/** Calls `close` on a mouse press outside the container or on Escape, while `open` holds: how a popover dismisses. */
export function useDismiss(container: RefObject<HTMLElement | null>, open: boolean, close: () => void): void {
  useEffect(() => {
    if (!open) return undefined

    function closeOnOutsidePress(event: MouseEvent) {
      if (container.current !== null && event.target instanceof Node && !container.current.contains(event.target)) close()
    }

    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') close()
    }

    document.addEventListener('mousedown', closeOnOutsidePress)
    document.addEventListener('keydown', closeOnEscape)

    return () => {
      document.removeEventListener('mousedown', closeOnOutsidePress)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [container, open, close])
}
