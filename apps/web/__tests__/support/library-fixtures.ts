import type {
  CategoryDetailResponse,
  LibraryEntryResponse,
  NovelResponse,
  ReadingStatus,
  LibraryItemResponse,
  ShelfRowResponse,
  ShelfSummaryResponse,
} from '@/lib/api/schema'

export function novel(id: number, title: string, author = 'An Author'): NovelResponse {
  return {
    id,
    title,
    author,
    coverImageUrl: null,
    createdAt: '2026-01-01T00:00:00Z',
    description: '',
    status: 'ONGOING',
  }
}

export function entry(followed: NovelResponse, status: ReadingStatus, addedAt = '2026-02-01T00:00:00Z'): LibraryEntryResponse {
  return { novel: followed, status, addedAt }
}

export function category(id: number, name: string, novels: NovelResponse[] = []): CategoryDetailResponse {
  return { id, name, novels }
}

export function shelfRow(id: number, name: string, count = 0): ShelfRowResponse {
  return { id, name, count, position: 0 }
}

export function shelfSummary(categories: ShelfRowResponse[] = []): ShelfSummaryResponse {
  return { allCount: 2, uncategorizedCount: 1, unreadChapters: 6, shelfVersion: 'shelves', categories }
}

export function filed(book: NovelResponse, status: ReadingStatus = 'PLAN_TO_READ', categoryIds: number[] = []): LibraryItemResponse {
  return { ...entry(book, status), categoryIds, membershipVersion: 'entry', readChapters: 0, totalChapters: 6 }
}
