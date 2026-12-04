import { useMutation } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import type { UpdateProfileRequest } from '@/lib/api/schema'
import { useSessionUpdate } from '@/modules/session'

/** Changes the fields the patch names, and leaves the others; the account the API answers becomes the session's. */
export function useUpdateProfile() {
  const updateSession = useSessionUpdate()

  return useMutation({
    mutationFn: (patch: UpdateProfileRequest) => call('patch', '/api/users/me', { body: patch }),
    onSuccess: updateSession,
  })
}
