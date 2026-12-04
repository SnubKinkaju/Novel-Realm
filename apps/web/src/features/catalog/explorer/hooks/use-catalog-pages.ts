import { useInfiniteQuery } from '@tanstack/react-query'
import { useCallback } from 'react'
import type { CatalogQuery } from '../types/explorer.types'
import { catalogPagesQuery } from './catalog.queries'

/**
 * The novels of the explorer's search, the pages loaded so far end to end. A failed next page keeps the novels already
 * shown; `loadMore` is a no-op while a page is on its way, so the scroll sentinel and the button never load one twice.
 */
export function useCatalogPages(query: CatalogQuery) {
  const result = useInfiniteQuery(catalogPagesQuery(query))
  const { fetchNextPage, hasNextPage, isFetchingNextPage, refetch } = result
  const pages = result.data?.pages

  const loadMore = useCallback(() => {
    if (hasNextPage) void fetchNextPage({ cancelRefetch: false })
  }, [fetchNextPage, hasNextPage])

  const retry = useCallback(() => {
    void refetch()
  }, [refetch])

  return {
    novels: pages?.flatMap((page) => page.content),
    total: pages?.at(-1)?.totalElements ?? 0,
    error: result.error,
    hasMore: hasNextPage,
    loadingMore: isFetchingNextPage,
    pagingError: result.isFetchNextPageError && !isFetchingNextPage ? result.error : null,
    loadMore,
    retry,
  }
}
