import { queryOptions } from '@tanstack/react-query'
import { readOptions } from '@/lib/api/api.query'
import { LIVE_POLL_MS, SLOW_POLL_MS } from '@/lib/config/polling.constants'
import { pollsClosely } from '../lib/ingestion-status.helpers'

/**
 * The running import and the queue, followed closely while something moves and slowly otherwise or after a failure,
 * which keeps the last status shown. The page is a monitor: it keeps polling while the tab is hidden.
 */
export const ingestionStatusQuery = () =>
  queryOptions({
    ...readOptions('/api/admin/ingestion/status'),
    refetchInterval: (query) => (pollsClosely(query.state) ? LIVE_POLL_MS : SLOW_POLL_MS),
    refetchIntervalInBackground: true,
  })
