import type { ChapterProgressResponse } from '@/lib/api/schema'
import type { useChapterBatches } from '@/modules/reading-progress'

export type SortDirection = 'asc' | 'desc'

/** The read states the list is filtered on, with the words of the app: all, unread, begun and not finished, read. */
export type ReadFilter = 'all' | 'unread' | 'started' | 'read'

export interface MarkFilter {
  read: ReadFilter
  favoritesOnly: boolean
}

/** How the reader looks at the chapters: a search on number or title, the order, and the filters. */
export interface ChapterView {
  search: string
  direction: SortDirection
  filter: MarkFilter
}

export type ChapterProgress = Pick<ChapterProgressResponse, 'read' | 'scrollPosition'>

/** What the reader has done of each chapter: its progress and whether it is a favourite. */
export interface ChapterMarks {
  progressById: ReadonlyMap<number, ChapterProgress>
  favoriteIds: ReadonlySet<number>
}

/**
 * A mark of several chapters waiting to run: the chapters whose state changes, their numbers to name them if it
 * fails, and the question to ask first, if any.
 */
export interface MarkRequest {
  ids: number[]
  numbers: number[]
  read: boolean
  question: string | null
}

/** What the reader can do to the chapters of the list; the owner of the progress and favourites carries it out. */
export interface ChapterActions {
  onToggleRead: (chapterId: number, read: boolean) => void
  onToggleFavorite: (chapterId: number) => void
  onMarkBatch: ReturnType<typeof useChapterBatches>
}
