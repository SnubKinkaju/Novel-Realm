import { readOptions } from '@/lib/api/api.query'

/** The novels the reader follows, with their reading status, newest first. */
export const libraryEntriesQuery = readOptions('/api/library')

/** The reader's shelves, each with its novels. */
export const categoriesQuery = readOptions('/api/categories')
