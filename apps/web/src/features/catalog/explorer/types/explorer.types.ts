import type { NovelStatus } from '@/lib/novels/novel.types'

export type CatalogSort = 'recent' | 'title' | 'popularity'

/** A status to filter on, or the empty string for every status: the value the status menu holds. */
export type StatusFilter = '' | NovelStatus

/** The search, filters and sort of a catalogue view, as its controls hold them. */
export interface CatalogFilters {
  /** The search term, trimmed; empty for no search. */
  search: string
  genreId: number | null
  status: StatusFilter
  sort: CatalogSort
}

/** The query parameters of `/api/novels` for a set of filters: a criterion is absent when it does not filter. */
export interface CatalogQuery {
  q?: string
  genreId?: number
  status?: NovelStatus
  sort: CatalogSort
}
