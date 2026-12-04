import { useMutation, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { applyFavoriteChange, type FavoriteChange } from '../lib/favorites.mappers'
import { favoriteQueries } from './favorites.queries'

function sendFavoriteChange({ chapterId, add }: FavoriteChange) {
  return add
    ? call('post', '/api/favorites/chapters/{chapterId}', { path: { chapterId } })
    : call('delete', '/api/favorites/chapters/{chapterId}', { path: { chapterId } })
}

/** The key of the bookmark changes of a novel, by which its page shows them before the API confirms them. */
export function favoriteChangeKey(novelId: number) {
  return ['favorites', 'change', novelId] as const
}

/**
 * Adds or removes a bookmark. The star flips as soon as it is clicked and flips back if the API refuses: the page shows
 * the pending changes (useChapterFavorites), so a failure needs no rollback.
 */
export function useChangeFavorite(novelId: number) {
  const client = useQueryClient()

  return useMutation({
    mutationKey: favoriteChangeKey(novelId),
    mutationFn: sendFavoriteChange,
    onSuccess: (created, { chapterId }) => {
      client.setQueryData(favoriteQueries.ofNovel(novelId).queryKey, (favorites) => applyFavoriteChange(favorites, chapterId, created))
    },
  })
}
