import { Delete02Icon, FavouriteIcon, Tick02Icon } from '@hugeicons/core-free-icons'
import { AnimatePresence } from 'motion/react'
import { useRef, useState } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { PopoverPanel } from '@/components/popover-panel/ui/popover-panel'
import { useDismiss } from '@/hooks/use-dismiss'
import { cn } from '@/lib/styling/class-names'
import { useNovelShelving, type NovelShelving } from '../hooks/use-novel-shelving'
import { CategoryChecklist } from './category-checklist'
import { ReadingStatusPicker } from './reading-status-picker'

const ADD_LABEL = 'Ajouter à ma bibliothèque'

function LibraryHeader({ shelving }: Readonly<{ shelving: NovelShelving }>) {
  if (shelving.inLibrary) {
    return (
      <div className='flex items-center gap-2.5 px-3.5 py-3'>
        <span className='grid size-7 place-items-center rounded-full bg-primary/15 text-primary'>
          <Icon icon={Tick02Icon} size={15} strokeWidth={2.5} />
        </span>
        <p className='text-sm font-semibold'>Dans ma bibliothèque</p>
      </div>
    )
  }

  return (
    <button
      type='button'
      onClick={() => {
        shelving.toggleLibrary(true)
      }}
      className='flex w-full items-center gap-2.5 px-3.5 py-3 text-sm font-semibold text-foreground transition-colors hover:bg-secondary'
    >
      <span className='grid size-7 place-items-center rounded-full bg-primary/15 text-primary'>
        <Icon icon={FavouriteIcon} size={15} strokeWidth={2.2} />
      </span>
      {ADD_LABEL}
    </button>
  )
}

function RemoveFromLibrary({ shelving }: Readonly<{ shelving: NovelShelving }>) {
  return (
    <div className='border-t border-border p-1.5'>
      <button
        type='button'
        onClick={() => {
          shelving.toggleLibrary(false)
        }}
        className='flex w-full items-center gap-2.5 rounded-lg px-2 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-destructive/10 hover:text-destructive'
      >
        <Icon icon={Delete02Icon} size={15} />
        Retirer de la bibliothèque
      </button>
    </div>
  )
}

/** The panel locks while a change is on its way, so that two clicks cannot race. */
function ShelvingPanel({ shelving }: Readonly<{ shelving: NovelShelving }>) {
  return (
    <PopoverPanel
      className={cn(
        'absolute right-0 top-10 z-30 w-64 overflow-hidden rounded-xl border border-border bg-popover shadow-2xl shadow-background/50',
        shelving.pending && 'pointer-events-none opacity-70',
      )}
    >
      <LibraryHeader shelving={shelving} />
      {shelving.inLibrary && shelving.status !== undefined && (
        <ReadingStatusPicker current={shelving.status} onChange={shelving.changeStatus} />
      )}
      <CategoryChecklist
        categories={shelving.categories}
        shelvedIn={shelving.shelvedIn}
        onToggle={shelving.toggleCategory}
        onCreate={shelving.createCategory}
      />
      {shelving.inLibrary && <RemoveFromLibrary shelving={shelving} />}
    </PopoverPanel>
  )
}

/**
 * The heart on a novel card and the panel it opens: follow or drop the novel, set its reading status, put it on shelves
 * and create one on the spot. Every page shelves a novel through it, so shelving works the same everywhere.
 */
export function ShelvingMenu({ novelId }: Readonly<{ novelId: number }>) {
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null)
  const shelving = useNovelShelving(novelId)

  useDismiss(container, open, () => {
    setOpen(false)
  })

  return (
    <div ref={container} className='relative'>
      <button
        type='button'
        onClick={() => {
          setOpen((wasOpen) => !wasOpen)
        }}
        aria-haspopup='menu'
        aria-expanded={open}
        aria-label={shelving.inLibrary ? 'Dans ma bibliothèque — gérer' : ADD_LABEL}
        title={shelving.inLibrary ? 'Dans ma bibliothèque' : ADD_LABEL}
        className='grid size-8 place-items-center rounded-full bg-background/55 text-foreground shadow-lg ring-1 ring-foreground/10 backdrop-blur-sm transition-colors hover:bg-background/70 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring'
      >
        <Icon
          icon={FavouriteIcon}
          size={16}
          strokeWidth={2}
          className={cn('transition-colors', shelving.inLibrary && 'fill-current text-primary')}
        />
      </button>

      <AnimatePresence>{open && <ShelvingPanel shelving={shelving} />}</AnimatePresence>
    </div>
  )
}
