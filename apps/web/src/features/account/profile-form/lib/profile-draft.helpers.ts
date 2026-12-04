import type { UpdateProfileRequest, UserResponse } from '@/lib/api/schema'
import { PSEUDO_MAX_LENGTH, PSEUDO_MIN_LENGTH } from '../constants/profile-form.constants'
import type { ProfileDraft } from '../types/profile-form.types'

/** The draft that starts from what the account holds. */
export function draftOf(user: UserResponse): ProfileDraft {
  return { pseudo: user.pseudo, bio: user.bio ?? '' }
}

export function isPseudoValid(pseudo: string): boolean {
  const length = pseudo.trim().length

  return length >= PSEUDO_MIN_LENGTH && length <= PSEUDO_MAX_LENGTH
}

/** The trimmed fields the draft changes, and only those: an empty bio erases it, an empty patch means nothing changed. */
export function profilePatchOf(draft: ProfileDraft, user: UserResponse): UpdateProfileRequest {
  const pseudo = draft.pseudo.trim()
  const bio = draft.bio.trim()
  const patch: UpdateProfileRequest = {}

  if (pseudo !== user.pseudo) patch.pseudo = pseudo

  if (bio !== (user.bio ?? '')) patch.bio = bio

  return patch
}

export function isPatchEmpty(patch: UpdateProfileRequest): boolean {
  return Object.keys(patch).length === 0
}
