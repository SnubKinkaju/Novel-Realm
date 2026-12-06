import { useQuery } from '@tanstack/react-query'
import { parseAsBoolean, parseAsInteger, parseAsString, parseAsStringLiteral, useQueryStates } from 'nuqs'
import { useEffect, useState } from 'react'
import type { ViewMode } from '@/components/view-toggle/ui/view-toggle'
import { readOptions } from '@/lib/api/api.query'
import type { LibraryBrowseSort } from '@/lib/api/schema'
import { readStored, writeStored } from '@/lib/storage/browser-storage'
import { READING_STATUS_ORDER } from '@/modules/shelving'
import type { SortOption } from '../types/shelf-board.types'

const sorts: Record<SortOption, LibraryBrowseSort> = { recent: 'ADDED', title: 'TITLE', unread: 'UNREAD' }
const filters = {
  q: parseAsString.withDefault(''),
  sort: parseAsStringLiteral(['recent', 'title', 'unread'] as const).withDefault('recent'),
  status: parseAsStringLiteral(READING_STATUS_ORDER),
  unread: parseAsBoolean.withDefault(false),
  page: parseAsInteger.withDefault(0),
}

export function useShelfBoard(active: 'all' | 'uncategorized' | number) {
  const [params, update] = useQueryStates(filters)
  const [view, setView] = useState<ViewMode>(() => (readStored('library-view') === 'list' ? 'list' : 'grid'))
  const computed = active === 'uncategorized' ? 'UNCATEGORIZED' : 'ALL'

  const result = useQuery(
    readOptions('/api/library/items', {
      query: {
        scope: typeof active === 'number' ? 'CATEGORY' : computed,
        ...(typeof active === 'number' ? { categoryId: active } : {}),
        q: params.q,
        ...(params.status === null ? {} : { status: params.status }),
        unreadOnly: params.unread,
        sort: sorts[params.sort],
        page: Math.max(0, params.page),
        size: 30,
      },
    }),
  )
  const last = result.data === undefined ? null : Math.max(0, result.data.items.totalPages - 1)

  useEffect(() => {
    if (last !== null && params.page > last) void update({ page: last })
  }, [last, params.page, update])

  return {
    result,
    ...params,
    view,
    update,
    setView: (value: ViewMode) => {
      setView(value)
      writeStored('library-view', value)
    },
    reset: () => void update(null),
  }
}
