import { describe, expect, it } from 'vitest'
import { historyQueries } from '@/modules/reading-progress/history/hooks/history.queries'

describe('history queries', () => {
  it('asks for a page of fifteen entries, of one novel only when it is filtered', () => {
    expect(historyQueries.page({ sort: 'date', page: 0 }).queryKey).toEqual([
      'api',
      'get',
      '/api/history',
      { query: { sort: 'date', page: 0, size: 15 } },
    ])
    expect(historyQueries.page({ sort: 'novel', page: 2, novelId: 9 }).queryKey[3]).toEqual({
      query: { novelId: 9, sort: 'novel', page: 2, size: 15 },
    })
  })
})
