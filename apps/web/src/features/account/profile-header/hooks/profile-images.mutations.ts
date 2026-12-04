import { useMutation } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import type { UserResponse } from '@/lib/api/schema'
import { useSessionUpdate } from '@/modules/session'
import type { ImageChange } from '../types/profile-header.types'

function sendAvatar(file: File | null): Promise<UserResponse> {
  return file === null ? call('delete', '/api/users/me/avatar') : call('post', '/api/users/me/avatar', { body: { file } })
}

function sendBanner(file: File | null): Promise<UserResponse> {
  return file === null ? call('delete', '/api/users/me/banner') : call('post', '/api/users/me/banner', { body: { file } })
}

/** Uploads or removes the avatar or the banner; the API answers with the account, which becomes the session's. */
export function useProfileImageChange() {
  const updateSession = useSessionUpdate()

  return useMutation({
    mutationFn: ({ target, file }: ImageChange) => (target === 'avatar' ? sendAvatar(file) : sendBanner(file)),
    onSuccess: updateSession,
  })
}
