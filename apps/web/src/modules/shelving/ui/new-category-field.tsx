import { PlusSignIcon, Tick02Icon } from '@hugeicons/core-free-icons'
import { useState, type SubmitEvent } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { focusOnMount } from '@/lib/dom/focus-on-mount'

// The longest name the API accepts for a shelf.
const NAME_MAX_LENGTH = 100

interface NewCategoryFieldProps {
  onCreate: (name: string, onCreated: () => void) => void
}

/** A button that unfolds into a field, to create a shelf from the menu without leaving it. */
export function NewCategoryField({ onCreate }: Readonly<NewCategoryFieldProps>) {
  const [creating, setCreating] = useState(false)
  const [name, setName] = useState('')

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const trimmed = name.trim()

    if (trimmed === '') return
    onCreate(trimmed, () => {
      setName('')
      setCreating(false)
    })
  }

  if (!creating) {
    return (
      <button
        type='button'
        onClick={() => {
          setCreating(true)
        }}
        className='mt-1 flex w-full items-center gap-2.5 rounded-lg px-2 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
      >
        <Icon icon={PlusSignIcon} size={15} strokeWidth={2.2} />
        Nouvelle étagère
      </button>
    )
  }

  return (
    <form onSubmit={submit} className='mt-1 flex gap-1.5 p-0.5'>
      <input
        ref={focusOnMount}
        value={name}
        onChange={(event) => {
          setName(event.target.value)
        }}
        placeholder="Nom de l'étagère…"
        maxLength={NAME_MAX_LENGTH}
        aria-label='Nom de la nouvelle étagère'
        className='h-8 min-w-0 flex-1 rounded-lg border border-transparent bg-secondary px-2.5 text-sm text-foreground outline-none placeholder:text-muted-foreground focus:border-ring/60'
      />
      <button
        type='submit'
        disabled={name.trim() === ''}
        aria-label="Créer l'étagère"
        className='grid size-8 shrink-0 place-items-center rounded-lg bg-primary text-primary-foreground transition-colors hover:bg-primary-active disabled:opacity-40'
      >
        <Icon icon={Tick02Icon} size={15} strokeWidth={2.5} />
      </button>
    </form>
  )
}
