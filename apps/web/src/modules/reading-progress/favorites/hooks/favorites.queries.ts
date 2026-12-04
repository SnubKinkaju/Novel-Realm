import { readOptions } from '@/lib/api/api.query'

export const favoriteQueries = {
  /** The chapters of a novel the signed-in reader bookmarked. */
  ofNovel: (novelId: number) => readOptions('/api/favorites/novels/{novelId}', { path: { novelId } }),
}
