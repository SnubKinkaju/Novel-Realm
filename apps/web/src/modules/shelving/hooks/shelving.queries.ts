import { readOptions } from '@/lib/api/api.query'

export const libraryEntriesQuery = readOptions('/api/library')
export const shelfSummaryQuery = readOptions('/api/categories/summary')
export const shelfPreferenceQuery = readOptions('/api/library/preferences')
export const filingQuery = (novelId: number) => readOptions('/api/library/{novelId}', { path: { novelId } })
