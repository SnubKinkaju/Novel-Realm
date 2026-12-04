import { Button } from '@/components/primitives/button'
import { MIN_PASSWORD_LENGTH } from '../constants/account-settings.constants'
import { usePasswordForm } from '../hooks/use-password-form'
import { PasswordField } from './password-field'

const TOO_SHORT = `Au moins ${String(MIN_PASSWORD_LENGTH)} caractères.`

/** The change of password of an account that signs in with one. */
export function PasswordForm() {
  const form = usePasswordForm()

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault()
        form.submit()
      }}
      className='mt-4 max-w-sm space-y-4'
    >
      <PasswordField
        id='mdp-actuel'
        label='Mot de passe actuel'
        value={form.draft.current}
        onChange={(value) => {
          form.edit('current', value)
        }}
        autoComplete='current-password'
      />
      <PasswordField
        id='mdp-nouveau'
        label='Nouveau mot de passe'
        value={form.draft.next}
        onChange={(value) => {
          form.edit('next', value)
        }}
        autoComplete='new-password'
        error={form.tooShort ? TOO_SHORT : null}
      />
      <PasswordField
        id='mdp-confirme'
        label='Confirmer le nouveau mot de passe'
        value={form.draft.confirmation}
        onChange={(value) => {
          form.edit('confirmation', value)
        }}
        autoComplete='new-password'
        error={form.mismatch ? 'Les deux mots de passe ne correspondent pas.' : null}
      />

      <div className='flex items-center gap-3'>
        <Button type='submit' disabled={!form.ready}>
          {form.saving ? 'Modification…' : 'Modifier le mot de passe'}
        </Button>
        {form.succeeded && (
          <p role='status' className='text-sm text-up'>
            Mot de passe modifié.
          </p>
        )}
        {form.failure !== null && (
          <p role='status' className='text-sm text-destructive'>
            {form.failure}
          </p>
        )}
      </div>
    </form>
  )
}
