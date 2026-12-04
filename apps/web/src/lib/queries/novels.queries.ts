import { readOptions } from '@/lib/api/api.query'

/** A novel with its genres and its rating: its page and the reader both show it. */
export const novelQuery = (novelId: number) => readOptions('/api/novels/{id}', { path: { id: novelId } })

/** The table of contents of a novel, sorted by chapter number by the API. */
export const novelChaptersQuery = (novelId: number) => readOptions('/api/chapters/novel/{novelId}', { path: { novelId } })
