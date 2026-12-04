import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import type { ViewMode } from '@/components/view-toggle/ui/view-toggle'
import {
  ExplorerHero,
  ExplorerResults,
  ExplorerToolbar,
  isFiltered,
  searchQueryOf,
  useCatalogPages,
  useExplorerFilters,
  useSearchDraft,
} from '@/features/catalog/explorer'
import { useProgressSummary } from '@/modules/reading-progress'
import { genresQuery } from '@/lib/queries/genres.queries'

/**
 * The explorer: the whole catalogue, with search, genre and status filters, sort and infinite scrolling. Its search,
 * filters and sort live in the URL, so a link shares them, a reload restores them and going back works.
 */
export function Component() {
  const explorer = useExplorerFilters()
  const [draft, setDraft] = useSearchDraft(explorer.filters.search, explorer.setSearch)
  const [view, setView] = useState<ViewMode>('grid')

  const genres = useQuery(genresQuery).data
  const catalog = useCatalogPages(searchQueryOf(explorer.filters))
  const { remainingByNovel } = useProgressSummary()

  return (
    <>
      <ExplorerHero novelCount={catalog.novels === undefined ? null : catalog.total} genreCount={genres?.length ?? null} />
      <ExplorerToolbar explorer={explorer} draft={draft} onDraftChange={setDraft} genres={genres} view={view} onViewChange={setView} />
      <ExplorerResults
        catalog={catalog}
        view={view}
        filtered={isFiltered(explorer.filters)}
        onReset={explorer.clearFilters}
        remainingByNovel={remainingByNovel}
      />
    </>
  )
}
