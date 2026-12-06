import type { useChapterSettings } from '@/modules/reading-progress'
import { Bookmark02Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'
import type { MarkFilter, ReadFilter } from '../types/chapter-list.types'

/** The read states with the words of the app. */
const READ_FILTERS: { value: ReadFilter; label: string }[] = [
  { value: 'all', label: 'Tous' },
  { value: 'unread', label: 'Non lus' },
  { value: 'started', label: 'En cours' },
  { value: 'read', label: 'Lus' },
]

/** A chip takes the accent while pressed. */
const CHIP_CLASS =
  'inline-flex h-7 items-center gap-1.5 rounded-full border border-border px-3 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground aria-pressed:border-primary/50 aria-pressed:bg-primary/10 aria-pressed:text-primary'

interface ChapterFilterBarProps {
  filter: MarkFilter
  onFilterChange: (filter: MarkFilter) => void
  /** The chapters shown and the chapters of the novel, once they are loaded. */
  shownCount: number
  totalCount: number
  /** Whether the search or a filter hides chapters: the count then says how many show, and they can be cleared. */
  filtered: boolean
  onClear: () => void
}

/** The filters of the chapter list, on the read state and the favourites, and how many chapters they leave shown. */
export function ChapterFilterBar({ filter, onFilterChange, shownCount, totalCount, filtered, onClear }: Readonly<ChapterFilterBarProps>) {
  return (
    <div className='mb-3 flex flex-wrap items-center gap-2'>
      <div role='group' aria-label='Filtrer par lecture' className='flex flex-wrap gap-1.5'>
        {READ_FILTERS.map(({ value, label }) => (
          <button
            key={value}
            type='button'
            aria-pressed={filter.read === value}
            onClick={() => {
              onFilterChange({ ...filter, read: value })
            }}
            className={CHIP_CLASS}
          >
            {label}
          </button>
        ))}
      </div>

      <button
        type='button'
        aria-pressed={filter.favoritesOnly}
        onClick={() => {
          onFilterChange({ ...filter, favoritesOnly: !filter.favoritesOnly })
        }}
        className={CHIP_CLASS}
      >
        <Icon icon={Bookmark02Icon} size={13} className={cn(filter.favoritesOnly && 'fill-current')} />
        Favoris
      </button>

      <div className='ml-auto flex items-center gap-3 text-xs text-muted-foreground'>
        <span role='status'>{filtered ? `${String(shownCount)} affichés sur ${String(totalCount)}` : null}</span>
        {filtered && (
          <button type='button' onClick={onClear} className='font-medium text-primary hover:underline'>
            Effacer les filtres
          </button>
        )}
      </div>
    </div>
  )
}

type Settings = ReturnType<typeof useChapterSettings>

export function ChapterViewControls({ settings }: Readonly<{ settings: Settings }>) {
  const view = settings.value

  return (
    <details className='mb-3 text-sm'>
      <summary className='w-fit cursor-pointer font-medium'>Réglages de la liste</summary>
      <fieldset disabled={settings.busy} className='mt-2 flex flex-wrap items-center gap-3'>
        <label>
          Appliquer à{' '}
          <select
            value={settings.account ? 'account' : 'novel'}
            onChange={(event) => {
              settings.setAccount(event.target.value === 'account')
            }}
          >
            <option value='novel'>{settings.customView ? 'Ce roman (personnalisé)' : 'Ce roman'}</option>
            <option value='account'>Défaut du compte</option>
          </select>
        </label>
        <label>
          Trier par{' '}
          <select
            value={view.sortBy ?? 'NUMBER'}
            onChange={(event) => {
              const value = event.target.value

              settings.change({ sortBy: value === 'TITLE' || value === 'ADDED_AT' ? value : 'NUMBER' })
            }}
          >
            <option value='NUMBER'>Numéro</option>
            <option value='TITLE'>Titre</option>
            <option value='ADDED_AT'>Date d’ajout</option>
          </select>
        </label>
        <label>
          <input
            type='checkbox'
            checked={view.displayMode === 'NUMBER_ONLY'}
            onChange={(event) => {
              settings.change({ displayMode: event.target.checked ? 'NUMBER_ONLY' : 'TITLE_AND_NUMBER' })
            }}
          />{' '}
          Numéro seulement
        </label>
        <button type='button' className='underline' onClick={settings.reset} disabled={!settings.account && !settings.customView}>
          {settings.account ? 'Rétablir les réglages initiaux' : 'Utiliser les réglages du compte'}
        </button>
      </fieldset>
      {settings.error && (
        <p role='alert'>
          Réglages indisponibles.{' '}
          <button type='button' onClick={settings.retry}>
            Réessayer
          </button>
        </p>
      )}
    </details>
  )
}
