import { queryOptions } from '@tanstack/react-query'
import { fetchSessionUser } from '../lib/session.service'

/**
 * The signed-in account, read once when the site opens and then changed only by signing in, signing out or editing the
 * profile: the route middleware reads it before any page renders.
 */
export const sessionQuery = queryOptions({
  queryKey: ['session'] as const,
  queryFn: ({ signal }) => fetchSessionUser(signal),
  staleTime: Infinity,
  retry: false,
})
