import { ArrowUpDownIcon, BookOpen01Icon, Search01Icon, Tag01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { SelectMenu, type SelectOption } from '@/components/select-menu/ui/select-menu'
import { ViewToggle, type ViewMode } from '@/components/view-toggle/ui/view-toggle'
import type { Genre } from '@/lib/novels/novel.types'
import { EXPLORER_SORT_OPTIONS, STATUS_OPTIONS } from '../constants/explorer.constants'
import type { useExplorerFilters } from '../hooks/use-explorer-filters'
import { isFiltered } from '../lib/catalog-search.helpers'
import { FilterChips } from './filter-chips'

interface ExplorerToolbarProps {
  explorer: ReturnType<typeof useExplorerFilters>
  /** The text of the search field, ahead of the search it commits. */
  draft: string
  onDraftChange: (text: string) => void
  genres: Genre[] | undefined
  view: ViewMode
  onViewChange: (view: ViewMode) => void
}

function genreOptionsOf(genres: Genre[] | undefined): SelectOption<string>[] {
  return [{ value: '', label: 'Tous les genres' }, ...(genres ?? []).map((genre) => ({ value: String(genre.id), label: genre.name }))]
}

/** The sticky bar of the explorer: search, genre, status, sort and layout, then the active filters as chips. */
export function ExplorerToolbar({ explorer, draft, onDraftChange, genres, view, onViewChange }: Readonly<ExplorerToolbarProps>) {
  const { filters } = explorer

  return (
    <div className='sticky top-16 z-30 bg-background/95 backdrop-blur-sm'>
      <div className='mx-auto max-w-7xl px-4 py-3 sm:px-6'>
        <div className='flex flex-wrap items-center gap-2 rounded-2xl border border-border/70 bg-card/60 p-2'>
          <div className='relative min-w-48 flex-1'>
            <span className='pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-muted-foreground'>
              <Icon icon={Search01Icon} size={17} />
            </span>
            <input
              value={draft}
              onChange={(event) => {
                onDraftChange(event.target.value)
              }}
              placeholder='Rechercher un titre, un auteur…'
              aria-label='Rechercher un roman'
              className='h-10 w-full rounded-xl border border-transparent bg-secondary pl-10 pr-4 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-ring/60 focus:bg-input'
            />
          </div>

          <SelectMenu
            value={filters.genreId === null ? '' : String(filters.genreId)}
            options={genreOptionsOf(genres)}
            onChange={(value) => {
              explorer.setGenre(value === '' ? null : Number(value))
            }}
            label='Filtrer par genre'
            icon={Tag01Icon}
            compactLabel
          />
          <SelectMenu
            value={filters.status}
            options={STATUS_OPTIONS}
            onChange={explorer.setStatus}
            label='Filtrer par statut'
            icon={BookOpen01Icon}
            compactLabel
          />
          <SelectMenu
            value={filters.sort}
            options={EXPLORER_SORT_OPTIONS}
            onChange={explorer.setSort}
            label='Trier'
            icon={ArrowUpDownIcon}
            compactLabel
          />

          <ViewToggle view={view} onChange={onViewChange} />
        </div>

        {isFiltered(filters) && (
          <FilterChips
            filters={filters}
            genreName={genres?.find((genre) => genre.id === filters.genreId)?.name}
            onClearSearch={() => {
              explorer.setSearch('')
            }}
            onClearGenre={() => {
              explorer.setGenre(null)
            }}
            onClearStatus={() => {
              explorer.setStatus('')
            }}
            onClearAll={explorer.clearFilters}
          />
        )}
      </div>
    </div>
  )
}
