import { FireIcon, SparklesIcon } from '@hugeicons/core-free-icons'
import { useQuery } from '@tanstack/react-query'
import { catalogListQuery, novelsOf } from '@/features/catalog/explorer'
import { FeaturedBanner } from '@/features/catalog/featured'
import { ContinueShelf, GenreShelf, HomeExplore, ShelfSection, useHomeExplore } from '@/features/catalog/shelves'
import { genresQuery } from '@/lib/queries/genres.queries'
import { historyQueries, useProgressSummary } from '@/modules/reading-progress'

/**
 * The home page, the shop window of the catalogue: the featured banner, shelves to resume reading and of the popular
 * and new novels, a row of genres, and an explorer section with search, filters and sort. The explorer page offers the
 * same, richer.
 */
export function Component() {
  const { remainingByNovel } = useProgressSummary()
  const history = useQuery(historyQueries.page({ sort: 'date', page: 0 })).data?.content
  const genres = useQuery(genresQuery).data ?? []

  const latest = useQuery({ ...catalogListQuery({ sort: 'recent' }), select: novelsOf })
  const popular = useQuery({ ...catalogListQuery({ sort: 'popularity' }), select: novelsOf })
  const explore = useHomeExplore()

  return (
    <div className='mx-auto max-w-7xl space-y-12 px-4 py-8 sm:px-6'>
      <FeaturedBanner latest={latest} />

      <ContinueShelf history={history} />

      <ShelfSection
        title='Populaires'
        icon={FireIcon}
        novels={popular}
        remainingByNovel={remainingByNovel}
        onSeeAll={() => {
          explore.showSorted('popularity')
        }}
      />
      <ShelfSection
        title='Nouveautés'
        icon={SparklesIcon}
        novels={latest}
        remainingByNovel={remainingByNovel}
        onSeeAll={() => {
          explore.showSorted('recent')
        }}
      />

      <GenreShelf genres={genres} onPick={explore.pickGenre} />

      <HomeExplore explore={explore} attachSection={explore.attachSection} genres={genres} remainingByNovel={remainingByNovel} />
    </div>
  )
}
