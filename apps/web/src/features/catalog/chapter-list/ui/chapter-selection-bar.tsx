import { CheckmarkSquare01Icon, SquareIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'

interface ChapterSelectionBarProps {
  onBookmarks: (enabled: boolean) => void
  selectedCount: number
  allSelected: boolean
  onToggleAll: () => void
  onMark: (read: boolean) => void
}

/** The actions of the selection mode: select every chapter shown, and mark the selection read or unread. */
export function ChapterSelectionBar({ selectedCount, allSelected, onToggleAll, onMark, onBookmarks }: Readonly<ChapterSelectionBarProps>) {
  return (
    <div className='mb-3 flex flex-wrap items-center gap-x-3 gap-y-2 rounded-lg border border-border bg-card px-3 py-2'>
      <button
        type='button'
        onClick={onToggleAll}
        className='inline-flex items-center gap-1.5 text-sm font-medium text-foreground transition-colors hover:text-primary'
      >
        <Icon
          icon={allSelected ? CheckmarkSquare01Icon : SquareIcon}
          size={17}
          className={allSelected ? 'text-primary' : 'text-muted-foreground'}
        />
        {allSelected ? 'Tout désélectionner' : 'Tout sélectionner'}
      </button>
      <span className='text-sm text-muted-foreground'>
        {selectedCount} sélectionné{selectedCount > 1 ? 's' : ''}
      </span>
      <div className='ml-auto flex flex-wrap items-center gap-2'>
        <Button
          size='sm'
          variant='outline'
          disabled={selectedCount === 0}
          onClick={() => {
            onBookmarks(true)
          }}
        >
          Ajouter les signets
        </Button>
        <Button
          size='sm'
          variant='outline'
          disabled={selectedCount === 0}
          onClick={() => {
            onBookmarks(false)
          }}
        >
          Retirer les signets
        </Button>
        <Button
          size='sm'
          onClick={() => {
            onMark(true)
          }}
          disabled={selectedCount === 0}
        >
          Marquer lu
        </Button>
        <Button
          variant='outline'
          size='sm'
          onClick={() => {
            onMark(false)
          }}
          disabled={selectedCount === 0}
        >
          Marquer non lu
        </Button>
      </div>
    </div>
  )
}
