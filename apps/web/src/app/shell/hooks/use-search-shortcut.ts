import { useEffect, type RefObject } from 'react'

/** Focuses the search field on Cmd+K or Ctrl+K. */
export function useSearchShortcut(field: RefObject<HTMLInputElement | null>): void {
  useEffect(() => {
    function focusOnShortcut(event: KeyboardEvent) {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        field.current?.focus()
      }
    }

    document.addEventListener('keydown', focusOnShortcut)

    return () => {
      document.removeEventListener('keydown', focusOnShortcut)
    }
  }, [field])
}
