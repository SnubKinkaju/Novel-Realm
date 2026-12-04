import { useState } from 'react'
import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'
import { useDeleteAccount } from '../hooks/account.mutations'

const LOST_DATA = [
  'Vos romans suivis et vos étagères',
  'Votre progression de lecture et votre historique',
  'Vos chapitres favoris et vos avis',
  'Votre avatar, votre bannière et vos préférences',
]

interface DeleteAccountDialogProps {
  pseudo: string
  open: boolean
  onClose: () => void
}

/**
 * The confirmation of the deletion: the button unlocks only once the reader has typed their pseudo, as GitHub asks for
 * a repository's name, so that a stray click cannot delete an account.
 */
export function DeleteAccountDialog({ pseudo, open, onClose }: Readonly<DeleteAccountDialogProps>) {
  const deletion = useDeleteAccount()
  const [confirmation, setConfirmation] = useState('')
  const matches = confirmation.trim() === pseudo

  function close() {
    setConfirmation('')
    deletion.reset()
    onClose()
  }

  return (
    <Modal
      open={open}
      onClose={close}
      title='Supprimer définitivement votre compte ?'
      description="Cette action est irréversible — il n'y a aucun moyen de récupérer vos données ensuite."
    >
      <div className='space-y-4'>
        <ul className='space-y-1.5 rounded-xl border border-border bg-secondary/40 p-4 text-sm text-muted-foreground'>
          {LOST_DATA.map((data) => (
            <li key={data}>• {data}</li>
          ))}
        </ul>

        <div className='space-y-1.5'>
          <label htmlFor='confirm-suppression' className='block text-sm'>
            Pour confirmer, saisissez <span className='font-semibold text-foreground'>{pseudo}</span> :
          </label>
          <input
            id='confirm-suppression'
            value={confirmation}
            onChange={(event) => {
              setConfirmation(event.target.value)
            }}
            autoComplete='off'
            placeholder={pseudo}
            className='h-11 w-full rounded-xl border border-transparent bg-secondary px-4 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground/50 focus:border-destructive/60 focus:bg-input'
          />
        </div>

        {deletion.isError && (
          <p role='alert' className='text-sm text-destructive'>
            {deletion.error.message}
          </p>
        )}

        <div className='flex justify-end gap-2'>
          <Button type='button' variant='ghost' className='rounded-full' onClick={close}>
            Annuler
          </Button>
          <Button
            type='button'
            variant='destructive'
            disabled={!matches || deletion.isPending}
            className='rounded-full px-5'
            onClick={() => {
              deletion.mutate()
            }}
          >
            {deletion.isPending ? 'Suppression…' : 'Supprimer définitivement'}
          </Button>
        </div>
      </div>
    </Modal>
  )
}
