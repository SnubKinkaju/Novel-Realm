import { useMutation } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import type { RegisterRequest } from '@/lib/api/schema'

/** Creates an account; the visitor then signs in with it. */
export function useRegister() {
  return useMutation({
    mutationFn: (account: RegisterRequest) => call('post', '/api/auth/register', { body: account }),
  })
}
