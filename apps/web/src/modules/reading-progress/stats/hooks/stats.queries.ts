import { readOptions } from '@/lib/api/api.query'

export const statsQueries = {
  /** The signed-in reader's reading statistics. */
  mine: readOptions('/api/users/me/stats'),
}
