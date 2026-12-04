import { describe, expect, it } from 'vitest'
import {
  isPasswordDraftComplete,
  passwordFailureMessage,
  passwordProblems,
} from '@/features/account/account-settings/lib/password-form.helpers'
import { ApiError } from '@/lib/api/api.error'

describe('passwordProblems', () => {
  it('says nothing of fields still empty', () => {
    expect(passwordProblems({ current: '', next: '', confirmation: '' })).toEqual({ tooShort: false, mismatch: false })
  })

  it('flags a new password under 8 characters, and a confirmation that differs', () => {
    expect(passwordProblems({ current: 'old', next: 'short', confirmation: 'shorts' })).toEqual({ tooShort: true, mismatch: true })
  })
})

describe('isPasswordDraftComplete', () => {
  it('wants the current password and a confirmed new one of 8 characters', () => {
    expect(isPasswordDraftComplete({ current: 'old', next: 'long enough', confirmation: 'long enough' })).toBe(true)
    expect(isPasswordDraftComplete({ current: '', next: 'long enough', confirmation: 'long enough' })).toBe(false)
    expect(isPasswordDraftComplete({ current: 'old', next: 'short', confirmation: 'short' })).toBe(false)
  })
})

describe('passwordFailureMessage', () => {
  it('names a wrong current password, and passes any other message on', () => {
    expect(passwordFailureMessage(new ApiError(403, 'Mot de passe actuel incorrect'))).toBe('Mot de passe actuel incorrect.')
    expect(passwordFailureMessage(new ApiError(400, 'Mot de passe trop faible'))).toBe('Mot de passe trop faible')
  })
})
