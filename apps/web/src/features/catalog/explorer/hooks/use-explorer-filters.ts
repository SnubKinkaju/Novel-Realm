import { parseAsInteger, parseAsString, parseAsStringLiteral, useQueryStates } from 'nuqs'
import { useCallback } from 'react'
import { CATALOG_SORTS, DEFAULT_SORT, NOVEL_STATUSES } from '../constants/explorer.constants'
import type { CatalogFilters, CatalogSort, StatusFilter } from '../types/explorer.types'

const FILTER_PARSERS = {
  search: parseAsString.withDefault(''),
  genreId: parseAsInteger,
  status: parseAsStringLiteral(NOVEL_STATUSES),
  sort: parseAsStringLiteral(CATALOG_SORTS).withDefault(DEFAULT_SORT),
}

const URL_KEYS = { urlKeys: { search: 'q' } } as const

// A discrete filter is a step that going back undoes; typing is not.
const PUSH = { history: 'push' } as const
const REPLACE = { history: 'replace' } as const

/**
 * The explorer's search, filters and sort, held in the URL (`?q=&genreId=&status=&sort=`): a link shares them, a reload
 * restores them and the back button steps through them. An empty value leaves its parameter out.
 */
export function useExplorerFilters() {
  const [params, setParams] = useQueryStates(FILTER_PARSERS, URL_KEYS)

  const filters: CatalogFilters = { ...params, search: params.search.trim(), status: params.status ?? '' }

  const setSearch = useCallback(
    (search: string) => {
      void setParams({ search }, REPLACE)
    },
    [setParams],
  )

  return {
    filters,
    setSearch,
    setGenre: (genreId: number | null) => void setParams({ genreId }, PUSH),
    setStatus: (status: StatusFilter) => void setParams({ status: status === '' ? null : status }, PUSH),
    setSort: (sort: CatalogSort) => void setParams({ sort }, PUSH),
    /** Clears the search and the filters, and keeps the sort. */
    clearFilters: () => void setParams({ search: null, genreId: null, status: null }, PUSH),
  }
}
