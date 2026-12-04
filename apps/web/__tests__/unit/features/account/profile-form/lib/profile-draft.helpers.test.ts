import { describe, expect, it } from 'vitest'
import { draftOf, isPatchEmpty, isPseudoValid, profilePatchOf } from '@/features/account/profile-form/lib/profile-draft.helpers'
import { account } from '../../../../../support/account-fixtures'

describe('draftOf', () => {
  it('starts from the account, an empty bio for none', () => {
    expect(draftOf(account({ pseudo: 'lectrice', bio: null }))).toEqual({ pseudo: 'lectrice', bio: '' })
  })
})

describe('isPseudoValid', () => {
  it('wants 3 to 30 characters once trimmed', () => {
    expect(isPseudoValid('abc')).toBe(true)
    expect(isPseudoValid('  ab  ')).toBe(false)
    expect(isPseudoValid('a'.repeat(30))).toBe(true)
    expect(isPseudoValid('a'.repeat(31))).toBe(false)
  })
})

describe('profilePatchOf', () => {
  const user = account({ pseudo: 'reader', bio: 'Une bio' })

  it('is empty while the trimmed draft matches the account', () => {
    expect(isPatchEmpty(profilePatchOf({ pseudo: ' reader ', bio: 'Une bio  ' }, user))).toBe(true)
  })

  it('names only the trimmed fields that changed', () => {
    expect(profilePatchOf({ pseudo: ' lectrice ', bio: 'Une bio' }, user)).toEqual({ pseudo: 'lectrice' })
  })

  it('sends an empty bio to erase it', () => {
    expect(profilePatchOf({ pseudo: 'reader', bio: '   ' }, user)).toEqual({ bio: '' })
  })
})
