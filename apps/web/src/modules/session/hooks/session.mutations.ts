import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { LoginRequest } from '@/lib/api/schema'
import { signIn, signOut } from '../lib/session.service'
import { sessionQuery } from './session.queries'

export function useSignIn() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: (credentials: LoginRequest) => signIn(credentials),
    onSuccess: (user) => {
      client.setQueryData(sessionQuery.queryKey, user)
    },
  })
}

/** Signs out, then forgets every read of the account that signed out. */
export function useSignOut() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: signOut,
    onSuccess: () => {
      client.clear()
      client.setQueryData(sessionQuery.queryKey, null)
    },
  })
}
