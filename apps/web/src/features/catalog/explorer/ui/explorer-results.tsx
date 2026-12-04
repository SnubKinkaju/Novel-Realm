import { SearchRemoveIcon } from '@hugeicons/core-free-icons'
import { AsyncRegion } from '@/components/async-region/ui/async-region'
import { RegionError } from '@/components/async-region/ui/region-error'
import { Icon } from '@/components/icon/ui/icon'
import { PosterCard } from '@/components/poster-card/ui/poster-card'
import { PosterSkeleton } from '@/components/poster-card/ui/poster-skeleton'
import type { ViewMode } from '@/components/view-toggle/ui/view-toggle'
import { ShelvablePoster } from '@/modules/shelving'
import { EXPLORER_GRID_CLASS } from '../constants/explorer.constants'
import type { useCatalogPages } from '../hooks/use-catalog-pages'
import { CatalogRow } from './catalog-row'
import { LoadMoreFooter } from './load-more-footer'

interface ExplorerResultsProps {
  catalog: ReturnType<typeof useCatalogPages>
  view: ViewMode
  /** Whether a search or filter is active, which the empty state offers to reset. */
  filtered: boolean
  onReset: () => void
  /** The chapters each novel has left to read, shown on its poster. */
  remainingByNovel: ReadonlyMap<number, number>
}

const SKELETON_KEYS = Array.from({ length: 18 }, (_, position) => `skeleton-${String(position)}`)

function statusText({ novels, error, total }: ExplorerResultsProps['catalog']): string {
  if (novels === undefined) return error === null ? 'Chargement du catalogue…' : ''

  if (novels.length === 0) return 'Aucun résultat'

  return `${total.toLocaleString('fr-FR')} roman${total > 1 ? 's' : ''}`
}

function EmptyState({ filtered, onReset }: Readonly<{ filtered: boolean; onReset: () => void }>) {
  return (
    <div className='rounded-2xl border border-border/70 bg-card/50 px-6 py-14 text-center'>
      <span className='mx-auto grid size-12 place-items-center rounded-full bg-primary/12 text-primary'>
        <Icon icon={SearchRemoveIcon} size={24} />
      </span>
      <p className='mt-4 text-sm text-muted-foreground'>Aucun roman ne correspond à votre recherche.</p>
      {filtered && (
        <button
          type='button'
          onClick={onReset}
          className='mt-4 inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline'
        >
          Réinitialiser les filtres
        </button>
      )}
    </div>
  )
}

/** The explorer's results: a live count, then the novels as a grid of posters or a list, and the next pages. */
export function ExplorerResults({ catalog, view, filtered, onReset, remainingByNovel }: Readonly<ExplorerResultsProps>) {
  return (
    <div className='mx-auto max-w-7xl px-4 py-8 sm:px-6'>
      {/* The visible count is also the live region that announces loading, the count or emptiness (WCAG 4.1.3). */}
      <p
        role='status'
        aria-live='polite'
        aria-busy={catalog.novels === undefined && catalog.error === null}
        className='mb-4 text-xs text-muted-foreground'
      >
        {statusText(catalog)}
      </p>

      <AsyncRegion
        read={{ data: catalog.novels, error: catalog.error }}
        pending={
          <div className={EXPLORER_GRID_CLASS}>
            {SKELETON_KEYS.map((key) => (
              <PosterSkeleton key={key} />
            ))}
          </div>
        }
        failed={(error) => <RegionError message={`Impossible de charger le catalogue : ${error.message}`} onRetry={catalog.retry} />}
        isEmpty={(novels) => novels.length === 0}
        empty={<EmptyState filtered={filtered} onReset={onReset} />}
      >
        {(novels) => (
          <>
            {view === 'grid' ? (
              <div className={EXPLORER_GRID_CLASS}>
                {novels.map((novel) => (
                  <ShelvablePoster key={novel.id} novelId={novel.id}>
                    <PosterCard novel={novel} remaining={remainingByNovel.get(novel.id)} />
                  </ShelvablePoster>
                ))}
              </div>
            ) : (
              <div className='flex flex-col gap-2'>
                {novels.map((novel) => (
                  <CatalogRow key={novel.id} novel={novel} />
                ))}
              </div>
            )}
            <LoadMoreFooter
              hasMore={catalog.hasMore}
              loadingMore={catalog.loadingMore}
              pagingError={catalog.pagingError}
              loadMore={catalog.loadMore}
            />
          </>
        )}
      </AsyncRegion>
    </div>
  )
}
