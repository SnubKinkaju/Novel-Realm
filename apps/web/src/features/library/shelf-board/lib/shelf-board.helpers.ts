import type { LibraryEntryResponse, NovelResponse, ReadingStatus } from '@/lib/api/schema'
import type { ShelfItem, SortOption } from '../types/shelf-board.types'

// Titles sort the way a French reader expects: accents and case do not split them.
const TITLE_LOCALE = 'fr'

function matchesSearch(novel: NovelResponse, needle: string): boolean {
  return needle === '' || novel.title.toLowerCase().includes(needle) || novel.author.toLowerCase().includes(needle)
}

function byTitle(left: ShelfItem, right: ShelfItem): number {
  return left.novel.title.localeCompare(right.novel.title, TITLE_LOCALE)
}

function orTitle(difference: number, left: ShelfItem, right: ShelfItem): number {
  return difference === 0 ? byTitle(left, right) : difference
}

function addedTime(item: ShelfItem): number {
  return item.addedAt === undefined ? 0 : Date.parse(item.addedAt)
}

/** The novels that match the search, by title or author, each with its library entry when the reader follows it. */
export function shelfItems(novels: readonly NovelResponse[], entries: readonly LibraryEntryResponse[], search: string): ShelfItem[] {
  const entryByNovel = new Map(entries.map((entry) => [entry.novel.id, entry]))
  const needle = search.trim().toLowerCase()

  return novels
    .filter((novel) => matchesSearch(novel, needle))
    .map((novel) => {
      const entry = entryByNovel.get(novel.id)

      return { novel, status: entry?.status, addedAt: entry?.addedAt }
    })
}

/** How many items carry each reading status, for the counts of the status filter. */
export function countByStatus(items: readonly ShelfItem[]): Map<ReadingStatus, number> {
  const counts = new Map<ReadingStatus, number>()

  for (const item of items) {
    if (item.status !== undefined) counts.set(item.status, (counts.get(item.status) ?? 0) + 1)
  }

  return counts
}

/** Sorts a copy of the items: newest in the library first, by title, or most chapters left to read first; ties by title. */
export function sortItems(items: readonly ShelfItem[], sort: SortOption, remainingByNovel: ReadonlyMap<number, number>): ShelfItem[] {
  const remaining = (item: ShelfItem) => remainingByNovel.get(item.novel.id) ?? 0

  return [...items].sort((left, right) => {
    switch (sort) {
      case 'title':
        return byTitle(left, right)
      case 'unread':
        return orTitle(remaining(right) - remaining(left), left, right)
      case 'recent':
        return orTitle(addedTime(right) - addedTime(left), left, right)
    }
  })
}
