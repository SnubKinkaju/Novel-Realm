import { Alert02Icon, Delete02Icon } from '@hugeicons/core-free-icons'
import { useState } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { DeleteAccountDialog } from './delete-account-dialog'

/** The deletion of the account, behind a warning and a confirmation dialog. */
export function DangerZone({ pseudo }: Readonly<{ pseudo: string }>) {
  const [open, setOpen] = useState(false)

  return (
    <>
      <section className='rounded-2xl border border-destructive/30 bg-destructive/5 p-5 sm:p-7'>
        <h2 className='flex items-center gap-2 font-heading text-base font-bold text-destructive'>
          <Icon icon={Alert02Icon} size={17} />
          Zone de danger
        </h2>
        <p className='mt-0.5 max-w-prose text-sm text-muted-foreground'>
          La suppression de votre compte est <strong className='text-foreground'>définitive</strong>. Votre bibliothèque, vos étagères,
          votre progression de lecture, vos favoris et vos avis seront effacés. Cette action ne peut pas être annulée.
        </p>
        <Button
          variant='destructive'
          className='mt-4'
          onClick={() => {
            setOpen(true)
          }}
        >
          <Icon icon={Delete02Icon} size={16} />
          Supprimer mon compte
        </Button>
      </section>

      <DeleteAccountDialog
        pseudo={pseudo}
        open={open}
        onClose={() => {
          setOpen(false)
        }}
      />
    </>
  )
}
