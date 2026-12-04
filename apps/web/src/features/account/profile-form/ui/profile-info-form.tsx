import { Button } from '@/components/primitives/button'
import type { UserResponse } from '@/lib/api/schema'
import { BIO_MAX_LENGTH, PSEUDO_MAX_LENGTH, PSEUDO_MIN_LENGTH } from '../constants/profile-form.constants'
import { useProfileForm } from '../hooks/use-profile-form'

const LENGTH_HINT = `Entre ${String(PSEUDO_MIN_LENGTH)} et ${String(PSEUDO_MAX_LENGTH)} caractères.`

/** The Profile tab: the pseudo and the bio. */
export function ProfileInfoForm({ user }: Readonly<{ user: UserResponse }>) {
  const form = useProfileForm(user)
  const { draft, update } = form

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault()
        form.save()
      }}
      className='space-y-5 rounded-2xl border border-border bg-card p-5 sm:p-7'
    >
      <div>
        <h2 className='font-heading text-base font-bold'>Identité</h2>
        <p className='mt-0.5 text-sm text-muted-foreground'>Votre pseudo est visible partout ; la bio n'apparaît que sur votre profil.</p>
      </div>

      <div className='space-y-1.5'>
        <label htmlFor='profil-pseudo' className='text-sm font-medium'>
          Pseudo
        </label>
        <input
          id='profil-pseudo'
          value={draft.pseudo}
          onChange={(event) => {
            form.edit({ pseudo: event.target.value })
          }}
          maxLength={PSEUDO_MAX_LENGTH}
          aria-invalid={!form.pseudoValid}
          className='h-10 w-full max-w-sm rounded-md border border-border bg-input/30 px-3 text-sm outline-none transition-colors focus:border-ring/60 aria-[invalid=true]:border-destructive'
        />
        <p className='text-xs text-muted-foreground'>
          {form.pseudoValid ? LENGTH_HINT : <span className='text-destructive'>{LENGTH_HINT}</span>}
        </p>
      </div>

      <div className='space-y-1.5'>
        <div className='flex items-baseline justify-between gap-3'>
          <label htmlFor='profil-bio' className='text-sm font-medium'>
            Bio
          </label>
          <span className='text-xs tabular-nums text-muted-foreground'>
            {draft.bio.length}/{BIO_MAX_LENGTH}
          </span>
        </div>
        <textarea
          id='profil-bio'
          value={draft.bio}
          onChange={(event) => {
            form.edit({ bio: event.target.value })
          }}
          maxLength={BIO_MAX_LENGTH}
          rows={4}
          placeholder='Quelques mots sur vous, vos genres préférés, votre novel du moment…'
          className='w-full resize-y rounded-md border border-border bg-input/30 px-3 py-2.5 text-sm leading-relaxed outline-none transition-colors placeholder:text-muted-foreground focus:border-ring/60'
        />
      </div>

      <div className='flex items-center gap-3'>
        <Button type='submit' disabled={!form.canSave}>
          {form.saving ? 'Enregistrement…' : 'Enregistrer'}
        </Button>
        {form.dirty && !form.saving && (
          <Button type='button' variant='ghost' onClick={form.cancel}>
            Annuler
          </Button>
        )}
        {update.isSuccess && (
          <p role='status' className='text-sm text-up'>
            Profil enregistré.
          </p>
        )}
        {update.isError && (
          <p role='status' className='text-sm text-destructive'>
            {update.error.message}
          </p>
        )}
      </div>
    </form>
  )
}
