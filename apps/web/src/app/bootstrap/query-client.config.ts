import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiError } from '@/lib/api/api.error'
import { sessionQuery } from '@/modules/session'

const UNAUTHORIZED = 401

/**
 * The cache of server state. The reads it replaces never retried and never refetched when the window regained focus;
 * a definition that needs either opts in beside its key.
 *
 * The session is read once and kept: a read or a write the API refuses with a 401 means it expired, so the cached
 * account is forgotten there, and the route guards then treat the visitor as signed out.
 */
export function createQueryClient(): QueryClient {
  const forgetExpiredSession = (error: Error) => {
    if (error instanceof ApiError && error.status === UNAUTHORIZED) client.setQueryData(sessionQuery.queryKey, null)
  }

  const client: QueryClient = new QueryClient({
    queryCache: new QueryCache({ onError: forgetExpiredSession }),
    mutationCache: new MutationCache({ onError: forgetExpiredSession }),
    defaultOptions: {
      queries: { retry: false, refetchOnWindowFocus: false },
      mutations: { retry: false },
    },
  })

  return client
}
