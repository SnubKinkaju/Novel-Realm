import type { CategoryDetailResponse, LibraryEntryResponse, NovelResponse, ReadingStatus } from '@/lib/api/schema'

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
