import { readOptions } from '@/lib/api/api.query'
import type { HistoryCriteria } from '../types/history.types'

const HISTORY_PAGE_SIZE = 15

export const historyQueries = {
  /** One page of the chapters the reader opened, newest first or grouped by novel. */
  page: ({ sort, page, novelId = null }: HistoryCriteria) =>
    readOptions('/api/history', {
      query: novelId === null ? { sort, page, size: HISTORY_PAGE_SIZE } : { novelId, sort, page, size: HISTORY_PAGE_SIZE },
    }),
}
