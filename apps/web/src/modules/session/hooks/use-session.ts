import { useQuery, useQueryClient } from '@tanstack/react-query'
import type { UserResponse } from '@/lib/api/schema'
import { sessionQuery } from './session.queries'

/**
 * The signed-in account, or null when the visitor is signed out. A guarded page still sees null for the instant between
 * signing out and leaving it, so it renders nothing of the account then.
 */
export function useSession(): UserResponse | null {
  return useQuery(sessionQuery).data ?? null
}

/** Replaces the signed-in account after the API answered an edit of the profile with its new state. */
export function useSessionUpdate(): (user: UserResponse) => void {
  const client = useQueryClient()

  return (user) => {
    client.setQueryData(sessionQuery.queryKey, user)
  }
}
