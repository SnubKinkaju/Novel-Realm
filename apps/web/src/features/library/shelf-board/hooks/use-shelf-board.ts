import { useMemo, useState } from 'react'
import type { ViewMode } from '@/components/view-toggle/ui/view-toggle'
import type { LibraryEntryResponse, NovelResponse } from '@/lib/api/schema'
import { countByStatus, shelfItems, sortItems } from '../lib/shelf-board.helpers'
import type { SortOption, StatusFilter } from '../types/shelf-board.types'

interface ShelfBoardSource {
  novels: readonly NovelResponse[]
  entries: readonly LibraryEntryResponse[]
  remainingByNovel: ReadonlyMap<number, number>
}

/**
 * The search, status filter, sort and view of the board, and the items they leave. The status counts are taken before
 * the status filter, so that each pill tells what choosing it would show.
 */
export function useShelfBoard({ novels, entries, remainingByNovel }: ShelfBoardSource) {
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState<StatusFilter>(null)
  const [sort, setSort] = useState<SortOption>('recent')
  const [view, setView] = useState<ViewMode>('grid')

  const matching = useMemo(() => shelfItems(novels, entries, search), [novels, entries, search])
  const items = useMemo(() => {
    const shown = statusFilter === null ? matching : matching.filter((item) => item.status === statusFilter)

    return sortItems(shown, sort, remainingByNovel)
  }, [matching, statusFilter, sort, remainingByNovel])
  const statusCounts = useMemo(() => countByStatus(matching), [matching])

  return {
    search,
    setSearch,
    statusFilter,
    setStatusFilter,
    sort,
    setSort,
    view,
    setView,
    items,
    statusCounts,
    filtered: search !== '' || statusFilter !== null,
    resetFilters: () => {
      setSearch('')
      setStatusFilter(null)
    },
  }
}

export type ShelfBoardState = ReturnType<typeof useShelfBoard>
