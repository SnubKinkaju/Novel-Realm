import { Bookshelf01Icon, Folder01Icon, FolderAddIcon, PlusSignIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import type { ShelfRowResponse } from '@/lib/api/schema'
import type { ActiveShelf } from '../types/categories.types'
import { RailChip, RailItem } from './category-rail-items'

const CREATE_LABEL = 'Nouvelle étagère'

interface CategoryRailProps {
  categories: readonly ShelfRowResponse[]
  active: ActiveShelf
  /** How many novels the reader follows, the count of the whole library. */
  uncategorizedCount: number
  totalCount: number
  onSelect: (shelf: ActiveShelf) => void
  onCreateClick: () => void
}

/** A shelf the rail offers: the whole library first, then each shelf of the reader. */
interface RailShelf {
  shelf: ActiveShelf
  icon: IconSvgElement
  label: string
  count: number
}

interface RailLayoutProps {
  shelves: readonly RailShelf[]
  active: ActiveShelf
  onSelect: (shelf: ActiveShelf) => void
  onCreateClick: () => void
}

function DesktopRail({ shelves, active, onSelect, onCreateClick }: Readonly<RailLayoutProps>) {
  return (
    <nav aria-label='Étagères' className='sticky top-24 hidden self-start lg:block'>
      <p className='px-3 text-[11px] font-semibold uppercase tracking-[0.16em] text-muted-foreground'>Étagères</p>

      <div className='mt-3 flex flex-col gap-0.5'>
        {shelves.map(({ shelf, icon, label, count }) => (
          <RailItem
            key={shelf}
            icon={icon}
            label={label}
            count={count}
            active={active === shelf}
            onClick={() => {
              onSelect(shelf)
            }}
          />
        ))}
      </div>

      <button
        type='button'
        onClick={onCreateClick}
        className='mt-3 flex w-full items-center justify-center gap-2 rounded-xl border border-dashed border-border px-3 py-2.5 text-sm font-medium text-muted-foreground transition-colors hover:border-primary/50 hover:bg-primary/8 hover:text-foreground'
      >
        <Icon icon={FolderAddIcon} size={16} />
        {CREATE_LABEL}
      </button>
    </nav>
  )
}

function MobileChips({ shelves, active, onSelect, onCreateClick }: Readonly<RailLayoutProps>) {
  return (
    <div className='no-scrollbar -mx-4 flex items-center gap-2 overflow-x-auto px-4 lg:hidden'>
      {shelves.map(({ shelf, label, count }) => (
        <RailChip
          key={shelf}
          label={label}
          count={count}
          active={active === shelf}
          onClick={() => {
            onSelect(shelf)
          }}
        />
      ))}
      <button
        type='button'
        onClick={onCreateClick}
        aria-label={CREATE_LABEL}
        title={CREATE_LABEL}
        className='grid size-9 shrink-0 place-items-center rounded-full border border-dashed border-border text-muted-foreground transition-colors hover:border-primary/50 hover:text-foreground'
      >
        <Icon icon={PlusSignIcon} size={16} strokeWidth={2.2} />
      </button>
    </div>
  )
}

/** The shelves, like a playlist rail: a side column on a desktop, scrolling chips on smaller screens. */
export function CategoryRail({ categories, active, totalCount, uncategorizedCount, onSelect, onCreateClick }: Readonly<CategoryRailProps>) {
  const shelves: RailShelf[] = [
    { shelf: 'all', icon: Bookshelf01Icon, label: 'Tous les romans', count: totalCount },
    ...(uncategorizedCount > 0
      ? [{ shelf: 'uncategorized' as const, icon: Folder01Icon, label: 'Sans étagère', count: uncategorizedCount }]
      : []),
    ...categories.map((category) => ({ shelf: category.id, icon: Folder01Icon, label: category.name, count: category.count })),
  ]

  return (
    <>
      <DesktopRail shelves={shelves} active={active} onSelect={onSelect} onCreateClick={onCreateClick} />
      <MobileChips shelves={shelves} active={active} onSelect={onSelect} onCreateClick={onCreateClick} />
    </>
  )
}
