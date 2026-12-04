import { ApiError } from '@/lib/api/api.error'
import type { ChapterResponse } from '@/lib/api/schema'

const NOT_FOUND = 404

const MISSING_CHAPTER_MESSAGE = "Ce chapitre n'existe pas."

/** An id of the route, which a mistyped address may leave as anything. */
export function isEntityId(id: number): boolean {
  return Number.isInteger(id) && id > 0
}

/** Why the chapter cannot be shown, or null while it can: an address naming no chapter, or the read that failed. */
export function chapterFailure(chapterId: number, error: Error | null): string | null {
  if (!isEntityId(chapterId)) return MISSING_CHAPTER_MESSAGE

  if (error === null) return null

  return error instanceof ApiError && error.status === NOT_FOUND ? MISSING_CHAPTER_MESSAGE : error.message
}

/** The chapters before and after one, in the novel's order, or null at either end and while the list is unknown. */
export function adjacentChapterIds(
  chapters: readonly ChapterResponse[] | undefined,
  chapterId: number,
): { previousId: number | null; nextId: number | null } {
  const index = chapters?.findIndex((chapter) => chapter.id === chapterId) ?? -1

  if (chapters === undefined || index === -1) return { previousId: null, nextId: null }

  return { previousId: chapters[index - 1]?.id ?? null, nextId: chapters[index + 1]?.id ?? null }
}
