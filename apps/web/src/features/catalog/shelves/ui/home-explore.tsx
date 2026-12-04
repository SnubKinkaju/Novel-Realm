import { ArrowUpDownIcon, BookOpen01Icon, Search01Icon } from '@hugeicons/core-free-icons'
import { useQuery } from '@tanstack/react-query'
import { AsyncRegion } from '@/components/async-region/ui/async-region'
import { Icon } from '@/components/icon/ui/icon'
import { PosterCard } from '@/components/poster-card/ui/poster-card'
import { PosterSkeleton } from '@/components/poster-card/ui/poster-skeleton'
import { SectionHeader } from '@/components/section-header/ui/section-header'
import { SelectMenu } from '@/components/select-menu/ui/select-menu'
import { catalogListQuery, HOME_GRID_CLASS, HOME_SORT_OPTIONS, novelsOf, searchQueryOf, STATUS_OPTIONS } from '@/features/catalog/explorer'
import { GenreBar } from '@/features/catalog/genres'
import type { Genre } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'
import { ShelvablePoster } from '@/modules/shelving'
import { EXPLORE_SKELETON_COUNT } from '../constants/shelves.constants'
import type { useHomeExplore } from '../hooks/use-home-explore'

interface HomeExploreProps {
  explore: ReturnType<typeof useHomeExplore>
  /** Receives the section's element, which the shelves above scroll to. */
  attachSection: (section: HTMLElement | null) => void
  genres: Genre[]
  /** The chapters each novel has left to read, shown on its poster. */
  remainingByNovel: ReadonlyMap<number, number>
}

const SKELETON_KEYS = Array.from({ length: EXPLORE_SKELETON_COUNT }, (_, position) => `skeleton-${String(position)}`)

function ExploreControls({ explore, genres }: Readonly<Pick<HomeExploreProps, 'explore' | 'genres'>>) {
  return (
    <div className='mb-5 rounded-2xl border border-border/70 bg-card/50 p-3'>
      <div className='flex flex-col gap-3 lg:flex-row lg:items-center'>
        <div className='relative flex-1'>
          <span className='pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-muted-foreground'>
            <Icon icon={Search01Icon} size={18} />
          </span>
          <input
            value={explore.draft}
            onChange={(event) => {
              explore.setDraft(event.target.value)
            }}
            placeholder='Rechercher un titre ou un auteur…'
            aria-label='Rechercher'
            className='h-10 w-full rounded-full border border-transparent bg-secondary pl-11 pr-4 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-ring/60 focus:bg-input'
          />
        </div>
        <div className='flex gap-2'>
          <SelectMenu
            value={explore.filters.status}
            options={STATUS_OPTIONS}
            onChange={explore.setStatus}
            label='Filtrer par statut'
            icon={BookOpen01Icon}
            compactLabel
          />
          <SelectMenu
            value={explore.filters.sort}
            options={HOME_SORT_OPTIONS}
            onChange={explore.setSort}
            label='Trier'
            icon={ArrowUpDownIcon}
            compactLabel
          />
        </div>
      </div>

      {genres.length > 0 && (
        <div className='mt-3 border-t border-border/70 pt-3'>
          <GenreBar genres={genres} activeId={explore.filters.genreId} onSelect={explore.setGenreId} />
        </div>
      )}
    </div>
  )
}

/** The home's explorer section: search, filters and sort over one large page of the catalogue. */
export function HomeExplore({ explore, attachSection, genres, remainingByNovel }: Readonly<HomeExploreProps>) {
  const novels = useQuery({ ...catalogListQuery(searchQueryOf(explore.filters)), select: novelsOf })

  return (
    <section ref={attachSection} id='explorer' className='scroll-mt-20'>
      <SectionHeader title='Explorer le catalogue' icon={Search01Icon} action={{ label: 'Vue complète', to: paths.explorer }} />
      <ExploreControls explore={explore} genres={genres} />

      <AsyncRegion
        read={novels}
        pending={
          <div className={HOME_GRID_CLASS}>
            {SKELETON_KEYS.map((key) => (
              <PosterSkeleton key={key} />
            ))}
          </div>
        }
        failed={(error) => (
          <p className='rounded-xl border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive'>
            Impossible de charger les romans : {error.message}
          </p>
        )}
        isEmpty={(list) => list.length === 0}
        empty={
          <p className='rounded-xl border border-border/70 bg-card/50 px-4 py-8 text-center text-sm text-muted-foreground'>
            Aucun roman ne correspond à votre recherche.
          </p>
        }
      >
        {(list) => (
          <>
            <p className='mb-3 text-xs text-muted-foreground'>
              {list.length} roman{list.length > 1 ? 's' : ''}
            </p>
            <div className={HOME_GRID_CLASS}>
              {list.map((novel) => (
                <ShelvablePoster key={novel.id} novelId={novel.id}>
                  <PosterCard novel={novel} remaining={remainingByNovel.get(novel.id)} />
                </ShelvablePoster>
              ))}
            </div>
          </>
        )}
      </AsyncRegion>
    </section>
  )
}
