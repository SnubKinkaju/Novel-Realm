import type { Chapter } from '@/lib/novels/novel.types'
import type { SortDirection } from '../types/chapter-list.types'

/** The chapters whose number or title holds the search, case aside, sorted by number in the given direction. */
export function visibleChapters(chapters: readonly Chapter[], search: string, direction: SortDirection): Chapter[] {
  const needle = search.trim().toLowerCase()
  const matching =
    needle === ''
      ? chapters
      : chapters.filter((chapter) => String(chapter.chapterNumber).includes(needle) || chapter.title.toLowerCase().includes(needle))
  const sign = direction === 'asc' ? 1 : -1

  return [...matching].sort((left, right) => sign * (left.chapterNumber - right.chapterNumber))
}
