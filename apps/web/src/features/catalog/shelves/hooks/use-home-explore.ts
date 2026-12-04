import { useState } from 'react'
import { useSearchDraft, type CatalogSort, type StatusFilter } from '@/features/catalog/explorer'

/**
 * The search, filters and sort of the home's explorer section, which the shelves above drive too: a genre tile filters
 * on its genre and a "see all" sorts, then both scroll down to the section.
 */
export function useHomeExplore() {
  const [section, setSection] = useState<HTMLElement | null>(null)

  const [search, setSearch] = useState('')
  const [draft, setDraft] = useSearchDraft(search, setSearch)

  const [genreId, setGenreId] = useState<number | null>(null)
  const [status, setStatus] = useState<StatusFilter>('')
  const [sort, setSort] = useState<CatalogSort>('recent')

  const reveal = () => {
    section?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }

  return {
    /** Receives the section's element, which the shelves scroll to. */
    attachSection: setSection,
    filters: { search, genreId, status, sort },
    draft,
    setDraft,
    setGenreId,
    setStatus,
    setSort,
    pickGenre: (id: number) => {
      setGenreId(id)
      reveal()
    },
    showSorted: (next: CatalogSort) => {
      setSort(next)
      reveal()
    },
  }
}
