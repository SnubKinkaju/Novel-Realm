import { useState } from 'react'

const EMPTY: ReadonlySet<number> = new Set()

/**
 * The selection mode of the chapter list: which chapters are picked for a batch action, among those shown in order.
 * Leaving the mode forgets the selection.
 */
export function useChapterSelection(shownIds: readonly number[]) {
  const [active, setActive] = useState(false)
  const [selected, setSelected] = useState<ReadonlySet<number>>(EMPTY)

  const allSelected = shownIds.length > 0 && shownIds.every((id) => selected.has(id))

  return {
    active,
    selected,
    allSelected,
    enter: () => {
      setActive(true)
    },
    exit: () => {
      setActive(false)
      setSelected(EMPTY)
    },
    toggle: (id: number) => {
      setSelected((previous) => {
        const next = new Set(previous)

        if (!next.delete(id)) next.add(id)

        return next
      })
    },
    /** Selects the chapter at this position of the list and every one shown after it. */
    selectFrom: (position: number) => {
      setSelected((previous) => new Set([...previous, ...shownIds.slice(position)]))
    },
    toggleAll: () => {
      setSelected(allSelected ? EMPTY : new Set(shownIds))
    },
  }
}
