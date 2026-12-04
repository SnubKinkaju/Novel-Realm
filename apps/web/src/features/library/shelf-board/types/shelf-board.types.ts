import type { NovelResponse, ReadingStatus } from '@/lib/api/schema'

export type SortOption = 'recent' | 'title' | 'unread'

/** The reading status the board shows only, or null for every status. */
export type StatusFilter = ReadingStatus | null

/** A novel on the board, with its reading status and the date it entered the library when the reader follows it. */
export interface ShelfItem {
  novel: NovelResponse
  status: ReadingStatus | undefined
  addedAt: string | undefined
}
