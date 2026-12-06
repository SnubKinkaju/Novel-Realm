import { useState } from 'react'
import type { Chapter } from '@/lib/novels/novel.types'
import type { useChapterSettings } from '@/modules/reading-progress'
import { filterByMarks, visibleChapters } from '../lib/chapter-filter.helpers'
import type { ChapterMarks, ChapterView, MarkFilter, ReadFilter } from '../types/chapter-list.types'

const FILTERS = { all: 'ALL', unread: 'UNREAD', started: 'IN_PROGRESS', read: 'READ' } as const
const LABELS = { ALL: 'all', UNREAD: 'unread', IN_PROGRESS: 'started', READ: 'read' } as const

export function useChapterView(chapters: readonly Chapter[], marks: ChapterMarks, settings: ReturnType<typeof useChapterSettings>) {
  const [search, setSearch] = useState('')
  const saved = settings.value
  const read: ReadFilter = LABELS[saved.readFilter ?? 'ALL']
  const view: ChapterView = {
    search,
    filter: { read, favoritesOnly: saved.bookmarkedOnly ?? false },
    direction: saved.sortDirection === 'DESC' ? 'desc' : 'asc',
  }
  const shown = filterByMarks(visibleChapters(chapters, search, view.direction, saved.sortBy ?? 'NUMBER'), view.filter, marks)

  return {
    view,
    shown,
    setSearch,
    flipDirection: () => {
      settings.change({ sortDirection: view.direction === 'asc' ? 'DESC' : 'ASC' })
    },
    setFilter: (filter: MarkFilter) => {
      settings.change({
        ...(filter.read === read ? {} : { readFilter: FILTERS[filter.read] }),
        ...(filter.favoritesOnly === view.filter.favoritesOnly ? {} : { bookmarkedOnly: filter.favoritesOnly }),
      })
    },
    clear: () => {
      setSearch('')
      settings.change({ readFilter: 'ALL', bookmarkedOnly: false })
    },
  }
}
