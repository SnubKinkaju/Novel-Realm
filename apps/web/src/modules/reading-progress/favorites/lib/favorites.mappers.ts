import type { ChapterFavoriteResponse } from '@/lib/api/schema'

/** A bookmark the reader is adding or removing, until the API confirms it. */
export interface FavoriteChange {
  chapterId: number
  add: boolean
}

/** Whether a pending mutation's variables are a bookmark change: the mutation cache types them as unknown. */
export function isFavoriteChange(variables: unknown): variables is FavoriteChange {
  return typeof variables === 'object' && variables !== null && 'chapterId' in variables && 'add' in variables
}

/** The bookmarked chapters as the reader sees them: the API's, with the changes it has not confirmed yet applied. */
export function toFavoriteIds(favorites: readonly ChapterFavoriteResponse[], pending: readonly FavoriteChange[]): ReadonlySet<number> {
  const ids = new Set(favorites.map((favorite) => favorite.chapterId))

  for (const change of pending) {
    if (change.add) ids.add(change.chapterId)
    else ids.delete(change.chapterId)
  }

  return ids
}

/** The bookmarks once the API confirmed a change: the bookmark it created, or none for the chapter. */
export function applyFavoriteChange(
  favorites: readonly ChapterFavoriteResponse[] | undefined,
  chapterId: number,
  created: ChapterFavoriteResponse | null,
): ChapterFavoriteResponse[] {
  const others = (favorites ?? []).filter((favorite) => favorite.chapterId !== chapterId)

  return created === null ? others : [...others, created]
}
