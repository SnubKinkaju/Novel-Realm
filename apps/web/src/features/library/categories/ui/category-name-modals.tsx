import { useState, type SubmitEvent } from 'react'
import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'
import type { CategoryDetailResponse } from '@/lib/api/schema'
import { focusOnMount } from '@/lib/dom/focus-on-mount'
import { useCreateCategory, useRenameCategory } from '@/modules/shelving'

// The longest name the API accepts for a shelf.
const NAME_MAX_LENGTH = 100

interface CategoryNameFormProps {
  initialName: string
  fieldLabel: string
  placeholder?: string
  submitLabel: string
  pendingLabel: string
  pending: boolean
  error: Error | null
  /** Receives the trimmed name, never empty. */
  onSubmit: (name: string) => void
  onCancel: () => void
}

interface CategoryModalProps {
  open: boolean
  onClose: () => void
}

/** The name of a shelf, created or renamed. A form lives as long as its modal is open, so each opening starts afresh. */
function CategoryNameForm({
  initialName,
  fieldLabel,
  placeholder,
  submitLabel,
  pendingLabel,
  pending,
  error,
  onSubmit,
  onCancel,
}: Readonly<CategoryNameFormProps>) {
  const [name, setName] = useState(initialName)

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const trimmed = name.trim()

    if (trimmed !== '') onSubmit(trimmed)
  }

  return (
    <form onSubmit={submit} className='flex flex-col gap-4'>
      <div>
        <input
          ref={focusOnMount}
          value={name}
          onChange={(event) => {
            setName(event.target.value)
          }}
          placeholder={placeholder}
          maxLength={NAME_MAX_LENGTH}
          aria-label={fieldLabel}
          className='h-11 w-full rounded-xl border border-transparent bg-secondary px-4 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-ring/60 focus:bg-input'
        />
        {error !== null && <p className='mt-2 text-sm text-destructive'>{error.message}</p>}
      </div>

      <div className='flex justify-end gap-2'>
        <Button type='button' variant='ghost' className='rounded-full' onClick={onCancel}>
          Annuler
        </Button>
        <Button type='submit' disabled={pending || name.trim() === ''} className='rounded-full px-5'>
          {pending ? pendingLabel : submitLabel}
        </Button>
      </div>
    </form>
  )
}

function CreateCategoryForm({ onDone }: Readonly<{ onDone: () => void }>) {
  const create = useCreateCategory()

  return (
    <CategoryNameForm
      initialName=''
      fieldLabel='Nom de la nouvelle étagère'
      placeholder='Ex. Coups de cœur, À relire…'
      submitLabel="Créer l'étagère"
      pendingLabel='Création…'
      pending={create.isPending}
      error={create.error}
      onSubmit={(name) => {
        create.mutate(name, { onSuccess: onDone })
      }}
      onCancel={onDone}
    />
  )
}

/** Keeping the same name closes the modal without asking the API. */
function RenameCategoryForm({ category, onDone }: Readonly<{ category: CategoryDetailResponse; onDone: () => void }>) {
  const rename = useRenameCategory()

  return (
    <CategoryNameForm
      initialName={category.name}
      fieldLabel="Nouveau nom de l'étagère"
      submitLabel='Renommer'
      pendingLabel='Renommage…'
      pending={rename.isPending}
      error={rename.error}
      onSubmit={(name) => {
        if (name === category.name) onDone()
        else rename.mutate({ categoryId: category.id, name }, { onSuccess: onDone })
      }}
      onCancel={onDone}
    />
  )
}

export function CreateCategoryModal({ open, onClose }: Readonly<CategoryModalProps>) {
  return (
    <Modal open={open} onClose={onClose} title='Nouvelle étagère' description='Organisez votre bibliothèque en collections personnalisées.'>
      <CreateCategoryForm onDone={onClose} />
    </Modal>
  )
}

export function RenameCategoryModal({
  category,
  open,
  onClose,
}: Readonly<CategoryModalProps & { category: CategoryDetailResponse | null }>) {
  return (
    <Modal open={open} onClose={onClose} title="Renommer l'étagère" description={category === null ? undefined : `« ${category.name} »`}>
      {category !== null && <RenameCategoryForm category={category} onDone={onClose} />}
    </Modal>
  )
}
