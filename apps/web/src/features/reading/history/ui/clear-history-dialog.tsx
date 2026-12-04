import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'

/** What the dialog clears: the whole history, or one novel's. */
export type HistoryClearing = { kind: 'all' } | { kind: 'novel'; novelId: number; title: string }

interface ClearHistoryDialogProps {
  clearing: HistoryClearing | null
  onCancel: () => void
  onConfirm: (clearing: HistoryClearing) => void
}

function warningOf(clearing: HistoryClearing | null): string {
  if (clearing === null) return ''

  return clearing.kind === 'all'
    ? "Toutes vos lectures seront retirées de l'historique. Cette action est irréversible."
    : `L'historique de « ${clearing.title} » sera supprimé. Cette action est irréversible.`
}

export function ClearHistoryDialog({ clearing, onCancel, onConfirm }: Readonly<ClearHistoryDialogProps>) {
  return (
    <Modal open={clearing !== null} onClose={onCancel} title={clearing?.kind === 'all' ? "Vider tout l'historique ?" : 'Vider ce roman ?'}>
      <p className='text-sm text-muted-foreground'>{warningOf(clearing)}</p>
      <div className='mt-6 flex justify-end gap-2'>
        <Button variant='ghost' size='sm' onClick={onCancel}>
          Annuler
        </Button>
        <Button
          variant='destructive'
          size='sm'
          onClick={() => {
            if (clearing !== null) onConfirm(clearing)
          }}
        >
          Supprimer
        </Button>
      </div>
    </Modal>
  )
}
