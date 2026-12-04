import { useMutation } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { call } from '@/lib/api/api.call'
import type { ChangePasswordRequest } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'
import { useSignOut } from '@/modules/session'

export function useChangePassword() {
  return useMutation({
    mutationFn: (passwords: ChangePasswordRequest) => call('put', '/api/users/me/password', { body: passwords }),
  })
}

/**
 * Signs out of this device, then opens the sign-in page. The navigation sits in the mutation's own onSuccess rather than
 * at the call site: signing out empties the session, which unmounts the profile before a call-site callback could run.
 */
export function useLeaveAccount() {
  const signOut = useSignOut()
  const navigate = useNavigate()

  return useMutation({
    mutationFn: () => signOut.mutateAsync(),
    onSuccess: () => navigate(paths.login),
  })
}

/**
 * Deletes the account and everything attached to it for good. The API closes the session on the way; signing out then
 * forgets the account on this device, and the sign-in page replaces the profile in the history.
 */
export function useDeleteAccount() {
  const signOut = useSignOut()
  const navigate = useNavigate()

  return useMutation({
    mutationFn: async () => {
      await call('delete', '/api/users/me')
      await signOut.mutateAsync()
    },
    onSuccess: () => navigate(paths.login, { replace: true }),
  })
}
