import { useState } from 'react'
import type { UserResponse } from '@/lib/api/schema'
import { draftOf, isPatchEmpty, isPseudoValid, profilePatchOf } from '../lib/profile-draft.helpers'
import type { ProfileDraft } from '../types/profile-form.types'
import { useUpdateProfile } from './profile.mutations'

/** The identity form: a draft kept here until it is saved, which then starts again from the account the API answers. */
export function useProfileForm(user: UserResponse) {
  const update = useUpdateProfile()
  const [draft, setDraft] = useState<ProfileDraft>(() => draftOf(user))

  const patch = profilePatchOf(draft, user)
  const dirty = !isPatchEmpty(patch)
  const pseudoValid = isPseudoValid(draft.pseudo)
  const saving = update.isPending

  return {
    draft,
    dirty,
    pseudoValid,
    saving,
    canSave: dirty && pseudoValid && !saving,
    update,
    edit: (change: Partial<ProfileDraft>) => {
      setDraft((current) => ({ ...current, ...change }))
    },
    save: () => {
      if (!dirty || !pseudoValid || saving) return

      update.mutate(patch, {
        onSuccess: (saved) => {
          setDraft(draftOf(saved))
        },
      })
    },
    cancel: () => {
      setDraft(draftOf(user))
      update.reset()
    },
  }
}
