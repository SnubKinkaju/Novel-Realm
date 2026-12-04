import { describe, expect, it } from 'vitest'
import { ingestionStatusQuery } from '@/features/ingestion/live-extraction/hooks/ingestion.queries'

describe('ingestionStatusQuery', () => {
  it('reads the status of the ingestion and keeps polling while the tab is hidden', () => {
    const options = ingestionStatusQuery()

    expect(options.queryKey).toEqual(['api', 'get', '/api/admin/ingestion/status', {}])
    expect(options.refetchIntervalInBackground).toBe(true)
  })
})
