import type { ChapterSort } from '@/lib/api/schema'
import type { Chapter } from '@/lib/novels/novel.types'
import type { ChapterMarks, ChapterProgress, MarkFilter, SortDirection } from '../types/chapter-list.types'

/** A position strictly between the start and the end of a chapter: the reader began it and left before its end. */
const FIRST_STARTED_PERCENT = 1
const LAST_STARTED_PERCENT = 99

/** The percentage of a chapter begun and left before its end, as the app shows it; null otherwise. */
function startedPercentOf(progress: ChapterProgress | undefined): number | null {
  if (progress === undefined || progress.read) return null

  const percent = progress.scrollPosition

  return percent >= FIRST_STARTED_PERCENT && percent <= LAST_STARTED_PERCENT ? percent : null
}

function matchesRead(filter: MarkFilter, progress: ChapterProgress | undefined): boolean {
  switch (filter.read) {
    case 'all':
      return true
    case 'unread':
      return progress?.read !== true
    case 'started':
      return startedPercentOf(progress) !== null
    case 'read':
      return progress?.read === true
  }
}

function sortKey(chapter: Chapter, sort: ChapterSort): string {
  if (sort === 'TITLE') return chapter.title.toLowerCase()

  // The catalog sends UTC instants. Omitting Z orders fractional seconds after the corresponding whole second.
  return sort === 'ADDED_AT' ? chapter.createdAt.replace(/Z$/, '') : ''
}

/** Match the chapter number or title, then sort with chapter number and ID as stable ties. */
export function visibleChapters(
  chapters: readonly Chapter[],
  search: string,
  direction: SortDirection,
  sort: ChapterSort = 'NUMBER',
): Chapter[] {
  const needle = search.trim().toLowerCase()
  const matching =
    needle === ''
      ? chapters
      : chapters.filter((chapter) => String(chapter.chapterNumber).includes(needle) || chapter.title.toLowerCase().includes(needle))
  const sign = direction === 'asc' ? 1 : -1

  return [...matching].sort((left, right) => {
    const leftKey = sortKey(left, sort)
    const rightKey = sortKey(right, sort)

    if (leftKey < rightKey) return -sign

    if (leftKey > rightKey) return sign

    return sign * (left.chapterNumber === right.chapterNumber ? left.id - right.id : left.chapterNumber - right.chapterNumber)
  })
}

export { startedPercentOf as startedPercent }

/** The chapters the read filter and the favourites keep, in the order given. */
export function filterByMarks(chapters: readonly Chapter[], filter: MarkFilter, marks: ChapterMarks): Chapter[] {
  return chapters.filter(
    (chapter) => matchesRead(filter, marks.progressById.get(chapter.id)) && (!filter.favoritesOnly || marks.favoriteIds.has(chapter.id)),
  )
}

/** Whether the filters hide chapters, the search aside. */
export function isMarkFiltered(filter: MarkFilter): boolean {
  return filter.read !== 'all' || filter.favoritesOnly
}
