import { useState } from 'react'
import { EMPTY_PASSWORD_DRAFT, isPasswordDraftComplete, passwordFailureMessage, passwordProblems } from '../lib/password-form.helpers'
import type { PasswordDraft } from '../types/account-settings.types'
import { useChangePassword } from './account.mutations'

/** The password form: its draft, what is wrong with it, and the change, after which the fields empty. */
export function usePasswordForm() {
  const change = useChangePassword()
  const [draft, setDraft] = useState<PasswordDraft>(EMPTY_PASSWORD_DRAFT)
  const ready = isPasswordDraftComplete(draft) && !change.isPending

  return {
    draft,
    ...passwordProblems(draft),
    ready,
    saving: change.isPending,
    succeeded: change.isSuccess,
    failure: change.isError ? passwordFailureMessage(change.error) : null,
    edit: (field: keyof PasswordDraft, value: string) => {
      setDraft((current) => ({ ...current, [field]: value }))
    },
    submit: () => {
      if (!ready) return

      change.mutate(
        { currentPassword: draft.current, newPassword: draft.next },
        {
          onSuccess: () => {
            setDraft(EMPTY_PASSWORD_DRAFT)
          },
        },
      )
    },
  }
}
