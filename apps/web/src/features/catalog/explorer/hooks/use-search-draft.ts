import { useCallback, useEffect, useState } from 'react'
import { SEARCH_DEBOUNCE_MS } from '../constants/explorer.constants'

/**
 * The text of a search field in front of the term it searches: the text follows every keystroke, and reaches `commit`
 * trimmed once typing pauses. When the term changes from elsewhere (the navbar search, a removed filter chip), the text
 * takes it, unless it already reads the same.
 *
 * `commit` must keep its identity across renders: a new one restarts the pause.
 */
export function useSearchDraft(term: string, commit: (term: string) => void) {
  const [draft, setDraft] = useState({ term, text: term })

  // Adjusting state to a changed input during render, which React supports, rather than an effect that would show the
  // stale text for one frame.
  if (draft.term !== term) setDraft({ term, text: draft.text.trim() === term ? draft.text : term })

  useEffect(() => {
    const trimmed = draft.text.trim()

    if (trimmed === term) return undefined
    const timer = setTimeout(() => {
      commit(trimmed)
    }, SEARCH_DEBOUNCE_MS)

    return () => {
      clearTimeout(timer)
    }
  }, [draft.text, term, commit])

  const change = useCallback(
    (text: string) => {
      setDraft({ term, text })
    },
    [term],
  )

  return [draft.text, change] as const
}
