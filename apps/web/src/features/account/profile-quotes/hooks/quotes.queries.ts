import { readOptions } from '@/lib/api/api.query'

export const quotePageQuery = (page: number) => readOptions('/api/me/quotes', { query: { page } })
