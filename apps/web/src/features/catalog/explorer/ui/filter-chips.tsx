import { Cancel01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { NOVEL_STATUS_LABELS } from '@/lib/novels/novel-status.constants'
import type { CatalogFilters } from '../types/explorer.types'

interface FilterChipsProps {
  filters: CatalogFilters
  /** The name of the filtered genre, once the genres are loaded. */
  genreName: string | undefined
  onClearSearch: () => void
  onClearGenre: () => void
  onClearStatus: () => void
  onClearAll: () => void
}

function FilterChip({ label, onRemove }: Readonly<{ label: string; onRemove: () => void }>) {
  return (
    <span className='inline-flex items-center gap-1.5 rounded-full border border-primary/30 bg-primary/10 py-1 pl-3 pr-1.5 text-xs font-semibold text-foreground'>
      {label}
      <button
        type='button'
        onClick={onRemove}
        aria-label={`Retirer le filtre ${label}`}
        className='grid size-4 place-items-center rounded-full text-muted-foreground transition-colors hover:bg-primary/20 hover:text-foreground'
      >
        <Icon icon={Cancel01Icon} size={12} strokeWidth={2.5} />
      </button>
    </span>
  )
}

/** The active search and filters, each removable on its own, and a way to clear them all. */
export function FilterChips({ filters, genreName, onClearSearch, onClearGenre, onClearStatus, onClearAll }: Readonly<FilterChipsProps>) {
  return (
    <div className='mt-3 flex flex-wrap items-center gap-2'>
      {filters.search !== '' && <FilterChip label={`« ${filters.search} »`} onRemove={onClearSearch} />}
      {genreName !== undefined && <FilterChip label={genreName} onRemove={onClearGenre} />}
      {filters.status !== '' && <FilterChip label={NOVEL_STATUS_LABELS[filters.status]} onRemove={onClearStatus} />}
      <button
        type='button'
        onClick={onClearAll}
        className='ml-1 text-xs font-semibold text-muted-foreground underline-offset-2 transition-colors hover:text-foreground hover:underline'
      >
        Tout effacer
      </button>
    </div>
  )
}
