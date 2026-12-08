import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'

interface MarkConfirmDialogProps {
  /** The question of the mark waiting to run; null when none waits. */
  question: string | null
  onConfirm: () => void
  onCancel: () => void
}

/** Asks before a mark that reaches many chapters, or chapters the filters hide. */
export function MarkConfirmDialog({ question, onConfirm, onCancel }: Readonly<MarkConfirmDialogProps>) {
  return (
    <Modal open={question !== null} onClose={onCancel} title='Marquer les chapitres' description={question ?? undefined}>
      <div className='flex justify-end gap-2'>
        <Button variant='ghost' onClick={onCancel}>
          Annuler
        </Button>
        <Button onClick={onConfirm}>Confirmer</Button>
      </div>
    </Modal>
  )
}
