import { readOptions } from '@/lib/api/api.query'

/** Every genre of the catalogue: the footer lists the first ones, the catalogue filters by them. */
export const genresQuery = readOptions('/api/genres')
