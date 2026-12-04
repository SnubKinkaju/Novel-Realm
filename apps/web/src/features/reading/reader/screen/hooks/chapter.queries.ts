import { readOptions } from '@/lib/api/api.query'

/** A chapter with its text, which only the reader shows. */
export const chapterQuery = (chapterId: number) => readOptions('/api/chapters/{id}', { path: { id: chapterId } })
