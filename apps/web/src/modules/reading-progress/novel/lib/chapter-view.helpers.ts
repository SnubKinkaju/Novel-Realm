import type { ChapterViewRequest } from '@/lib/api/schema'

export const INHERITED_VIEW: ChapterViewRequest = {
  readFilter: null,
  bookmarkedOnly: null,
  sortBy: null,
  sortDirection: null,
  displayMode: null,
}
export const STANDARD_VIEW: ChapterViewRequest = {
  readFilter: 'ALL',
  bookmarkedOnly: false,
  sortBy: 'NUMBER',
  sortDirection: 'ASC',
  displayMode: 'TITLE_AND_NUMBER',
}
