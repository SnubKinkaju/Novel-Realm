import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'
import type { ShelfRowResponse } from '@/lib/api/schema'
import { useDeleteCategory } from '@/modules/shelving'

interface DeleteCategoryConfirmProps {
  category: ShelfRowResponse
  onCancel: () => void
  onDeleted: () => void
}

interface DeleteCategoryModalProps {
  category: ShelfRowResponse | null
  open: boolean
  onClose: () => void
  onDeleted: () => void
}

function DeleteCategoryConfirm({ category, onCancel, onDeleted }: Readonly<DeleteCategoryConfirmProps>) {
  const remove = useDeleteCategory()

  return (
    <>
      <p className='text-sm leading-relaxed text-muted-foreground'>
        Cette étagère contient {category.count} romans. Ceux qui perdent leur dernière étagère seront dans « Sans étagère ».
      </p>
      {remove.error !== null && <p className='mt-3 text-sm text-destructive'>{remove.error.message}</p>}
      <div className='mt-5 flex justify-end gap-2'>
        <Button type='button' variant='ghost' className='rounded-full' onClick={onCancel}>
          Annuler
        </Button>
        <Button
          type='button'
          variant='destructive'
          disabled={remove.isPending}
          className='rounded-full px-5'
          onClick={() => {
            remove.mutate(category.id, { onSuccess: onDeleted })
          }}
        >
          {remove.isPending ? 'Suppression…' : 'Supprimer'}
        </Button>
      </div>
    </>
  )
}

/** Deleting a shelf keeps its novels in the library. */
export function DeleteCategoryModal({ category, open, onClose, onDeleted }: Readonly<DeleteCategoryModalProps>) {
  return (
    <Modal open={open} onClose={onClose} title="Supprimer l'étagère" description={category === null ? undefined : `« ${category.name} »`}>
      {category !== null && <DeleteCategoryConfirm category={category} onCancel={onClose} onDeleted={onDeleted} />}
    </Modal>
  )
}
