import type { LibraryBrowseResponse, LibraryItemResponse } from '@/lib/api/schema'
import { READING_STATUS_ORDER } from '@/modules/shelving'

export function statusCounts(result?: LibraryBrowseResponse) {
  return new Map(READING_STATUS_ORDER.map((status) => [status, result?.statusCounts[status] ?? 0]))
}

export function remainingByNovel(rows: readonly LibraryItemResponse[]) {
  return new Map(rows.map((row) => [row.novel.id, row.totalChapters - row.readChapters]))
}
