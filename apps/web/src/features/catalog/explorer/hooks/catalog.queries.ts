import { infiniteQueryOptions } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { readOptions } from '@/lib/api/api.query'
import { CATALOG_LIST_SIZE, CATALOG_PAGE_SIZE } from '../constants/explorer.constants'
import { nextPageOf } from '../lib/catalog-search.helpers'
import type { CatalogQuery } from '../types/explorer.types'

const SEARCH_PATH = '/api/novels'

/** One large page of the catalogue, for the views that do not page: the home shelves and its explorer section. */
export const catalogListQuery = (query: CatalogQuery) => readOptions(SEARCH_PATH, { query: { ...query, page: 0, size: CATALOG_LIST_SIZE } })

/**
 * The explorer's search, page after page. Its key extends the shape of `readOptions`, so that an invalidation of
 * `under('/api/novels')` reaches it too.
 */
export const catalogPagesQuery = (query: CatalogQuery) =>
  infiniteQueryOptions({
    queryKey: ['api', 'get', SEARCH_PATH, { query }, 'pages'] as const,
    queryFn: ({ pageParam, signal }) => call('get', SEARCH_PATH, { query: { ...query, page: pageParam, size: CATALOG_PAGE_SIZE }, signal }),
    initialPageParam: 0,
    getNextPageParam: nextPageOf,
  })
