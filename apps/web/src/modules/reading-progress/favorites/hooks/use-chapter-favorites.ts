import { useMutationState, useQuery } from '@tanstack/react-query'
import { useCallback, useMemo } from 'react'
import type { ChapterFavoriteResponse } from '@/lib/api/schema'
import { isFavoriteChange, toFavoriteIds } from '../lib/favorites.mappers'
import { favoriteChangeKey, useChangeFavorite } from './favorites.mutations'
import { favoriteQueries } from './favorites.queries'

const NO_FAVORITES: readonly ChapterFavoriteResponse[] = []

/** The chapters of a novel the reader bookmarked, with the changes still on their way, and the toggle of one. */
export function useChapterFavorites(novelId: number) {
  const { data = NO_FAVORITES, isPending } = useQuery(favoriteQueries.ofNovel(novelId))
  const changeFavorite = useChangeFavorite(novelId).mutate
  const pending = useMutationState({
    filters: { mutationKey: favoriteChangeKey(novelId), status: 'pending' },
    select: (mutation) => mutation.state.variables,
  })
  const favoriteIds = useMemo(() => toFavoriteIds(data, pending.filter(isFavoriteChange)), [data, pending])

  return {
    favoriteIds,
    loaded: !isPending,
    toggleFavorite: useCallback(
      (chapterId: number) => {
        changeFavorite({ chapterId, add: !favoriteIds.has(chapterId) })
      },
      [changeFavorite, favoriteIds],
    ),
  }
}
