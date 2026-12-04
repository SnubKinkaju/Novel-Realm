import { ArrowUpDownIcon, Search01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { SelectMenu } from '@/components/select-menu/ui/select-menu'
import { ViewToggle, type ViewMode } from '@/components/view-toggle/ui/view-toggle'
import { SORT_OPTIONS } from '../constants/shelf-board.constants'
import type { SortOption } from '../types/shelf-board.types'

interface BoardToolbarProps {
  search: string
  onSearch: (search: string) => void
  sort: SortOption
  onSort: (sort: SortOption) => void
  view: ViewMode
  onView: (view: ViewMode) => void
}

/** The search over titles and authors, the sort and the choice between grid and list. */
export function BoardToolbar({ search, onSearch, sort, onSort, view, onView }: Readonly<BoardToolbarProps>) {
  return (
    <div className='mt-4 flex items-center gap-2 rounded-2xl border border-border/70 bg-card/60 p-2'>
      <div className='relative min-w-0 flex-1'>
        <span className='pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-muted-foreground'>
          <Icon icon={Search01Icon} size={17} />
        </span>
        <input
          value={search}
          onChange={(event) => {
            onSearch(event.target.value)
          }}
          placeholder='Rechercher un titre, un auteur…'
          aria-label='Rechercher dans ma bibliothèque'
          className='h-10 w-full rounded-xl border border-transparent bg-secondary pl-10 pr-4 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-ring/60 focus:bg-input'
        />
      </div>
      <SelectMenu value={sort} options={SORT_OPTIONS} onChange={onSort} label='Trier' icon={ArrowUpDownIcon} compactLabel />
      <ViewToggle view={view} onChange={onView} />
    </div>
  )
}
