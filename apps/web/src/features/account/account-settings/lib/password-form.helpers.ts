import { ApiError } from '@/lib/api/api.error'
import { MIN_PASSWORD_LENGTH } from '../constants/account-settings.constants'
import type { PasswordDraft } from '../types/account-settings.types'

const FORBIDDEN = 403

export const EMPTY_PASSWORD_DRAFT: PasswordDraft = { current: '', next: '', confirmation: '' }

/** What the form says of the new password as it is typed; nothing about a field still empty. */
export function passwordProblems(draft: PasswordDraft): { tooShort: boolean; mismatch: boolean } {
  return {
    tooShort: draft.next.length > 0 && draft.next.length < MIN_PASSWORD_LENGTH,
    mismatch: draft.confirmation.length > 0 && draft.next !== draft.confirmation,
  }
}

/** Whether the draft can be sent: every field filled, a new password long enough and confirmed. */
export function isPasswordDraftComplete(draft: PasswordDraft): boolean {
  return draft.current.length > 0 && draft.next.length >= MIN_PASSWORD_LENGTH && draft.next === draft.confirmation
}

/** The API answers 403 when the current password is wrong, which the form says in its own words. */
export function passwordFailureMessage(error: Error): string {
  return error instanceof ApiError && error.status === FORBIDDEN ? 'Mot de passe actuel incorrect.' : error.message
}
