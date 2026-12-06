import { ArrowUpDownIcon, Cancel01Icon, Search01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import type { SortDirection } from '../types/chapter-list.types'

interface ChapterToolbarProps {
  /** The number of chapters, once they are loaded. */
  count: number | undefined
  search: string
  onSearchChange: (search: string) => void
  direction: SortDirection
  sortDisabled: boolean
  onFlipDirection: () => void
  selecting: boolean
  onStartSelecting: () => void
  onStopSelecting: () => void
}

/** The head of the chapter list: its count, a search on number or title, the order, and the selection mode. */
export function ChapterToolbar(props: Readonly<ChapterToolbarProps>) {
  const { count, search, onSearchChange, direction, onFlipDirection, selecting, onStartSelecting, onStopSelecting } = props

  return (
    <div className='mb-4 flex flex-wrap items-center gap-3'>
      <h2 className='flex items-baseline gap-2 text-xs font-medium uppercase tracking-wide text-muted-foreground'>
        Chapitres
        {count !== undefined && <span className='text-sm font-semibold normal-case tracking-normal text-foreground/70'>{count}</span>}
      </h2>

      <div className='ml-auto flex flex-wrap items-center gap-2'>
        <div className='relative'>
          <Icon
            icon={Search01Icon}
            size={15}
            className='pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-muted-foreground'
          />
          <input
            type='search'
            value={search}
            onChange={(event) => {
              onSearchChange(event.target.value)
            }}
            placeholder='N° ou titre…'
            aria-label='Rechercher un chapitre'
            className='h-8 w-40 rounded-md border border-border bg-input/30 pl-8 pr-2.5 text-sm outline-none transition-colors focus:border-ring/60 sm:w-48'
          />
        </div>

        <Button variant='outline' size='sm' disabled={props.sortDisabled} onClick={onFlipDirection} title="Inverser l'ordre">
          <Icon icon={ArrowUpDownIcon} size={15} />
          {direction === 'asc' ? 'Croissant' : 'Décroissant'}
        </Button>

        {selecting ? (
          <Button variant='ghost' size='sm' onClick={onStopSelecting}>
            <Icon icon={Cancel01Icon} size={15} />
            Annuler
          </Button>
        ) : (
          <Button variant='outline' size='sm' onClick={onStartSelecting}>
            Sélectionner
          </Button>
        )}
      </div>
    </div>
  )
}
