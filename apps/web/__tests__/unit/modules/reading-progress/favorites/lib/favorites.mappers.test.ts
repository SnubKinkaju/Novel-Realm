import { describe, expect, it } from 'vitest'
import type { ChapterFavoriteResponse } from '@/lib/api/schema'
import { applyFavoriteChange, isFavoriteChange, toFavoriteIds } from '@/modules/reading-progress/favorites/lib/favorites.mappers'

const favorite = (chapterId: number): ChapterFavoriteResponse => ({
  chapterId,
  novelId: 7,
  chapterNumber: chapterId,
  title: `Chapitre ${String(chapterId)}`,
  favoritedAt: '2026-11-01T10:00:00Z',
})

describe('favorites mappers', () => {
  it('shows the changes the API has not confirmed over its bookmarks', () => {
    const ids = toFavoriteIds(
      [favorite(1), favorite(2)],
      [
        { chapterId: 2, add: false },
        { chapterId: 5, add: true },
      ],
    )

    expect([...ids].sort()).toEqual([1, 5])
  })

  it('applies a confirmed change to the bookmarks', () => {
    expect(applyFavoriteChange([favorite(1)], 2, favorite(2))).toEqual([favorite(1), favorite(2)])
    expect(applyFavoriteChange([favorite(1), favorite(2)], 1, null)).toEqual([favorite(2)])
    expect(applyFavoriteChange(undefined, 3, favorite(3))).toEqual([favorite(3)])
  })

  it('recognises the variables of a bookmark change', () => {
    expect(isFavoriteChange({ chapterId: 1, add: true })).toBe(true)
    expect(isFavoriteChange(undefined)).toBe(false)
    expect(isFavoriteChange({ chapterId: 1 })).toBe(false)
  })
})
