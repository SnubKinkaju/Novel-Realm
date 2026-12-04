import type { CatalogFilters, CatalogQuery } from '../types/explorer.types'

interface PageEnvelope {
  page: number
  totalPages: number
}

/** The query of `/api/novels` for a set of filters: an empty search or filter is left out, which the API reads as "any". */
export function searchQueryOf({ search, genreId, status, sort }: CatalogFilters): CatalogQuery {
  return {
    ...(search === '' ? {} : { q: search }),
    ...(genreId === null ? {} : { genreId }),
    ...(status === '' ? {} : { status }),
    sort,
  }
}

/** Whether a search or a filter narrows the catalogue; the sort alone does not. */
export function isFiltered({ search, genreId, status }: CatalogFilters): boolean {
  return search !== '' || genreId !== null || status !== ''
}

/** The number of the page after this one, or undefined when it was the last. */
export function nextPageOf({ page, totalPages }: PageEnvelope): number | undefined {
  return page + 1 < totalPages ? page + 1 : undefined
}

/** The novels of a page of the catalogue: the `select` of the views that do not page. */
export function novelsOf<T>({ content }: { content: T[] }): T[] {
  return content
}
