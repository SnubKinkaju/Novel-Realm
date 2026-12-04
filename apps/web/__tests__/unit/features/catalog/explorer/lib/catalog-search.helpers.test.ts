import { describe, expect, it } from 'vitest'
import { isFiltered, nextPageOf, novelsOf, searchQueryOf } from '@/features/catalog/explorer/lib/catalog-search.helpers'

const NO_FILTER = { search: '', genreId: null, status: '', sort: 'recent' } as const

describe('searchQueryOf', () => {
  it('leaves out every criterion that does not filter', () => {
    expect(searchQueryOf(NO_FILTER)).toEqual({ sort: 'recent' })
  })

  it('sends the search as q, with the genre and the status', () => {
    expect(searchQueryOf({ search: 'dragon', genreId: 3, status: 'COMPLETED', sort: 'title' })).toEqual({
      q: 'dragon',
      genreId: 3,
      status: 'COMPLETED',
      sort: 'title',
    })
  })
})

describe('isFiltered', () => {
  it('is false for the sort alone', () => {
    expect(isFiltered({ ...NO_FILTER, sort: 'popularity' })).toBe(false)
  })

  it('is true as soon as a search, a genre or a status narrows the catalogue', () => {
    expect(isFiltered({ ...NO_FILTER, search: 'dragon' })).toBe(true)
    expect(isFiltered({ ...NO_FILTER, genreId: 1 })).toBe(true)
    expect(isFiltered({ ...NO_FILTER, status: 'ONGOING' })).toBe(true)
  })
})

describe('nextPageOf', () => {
  it('answers the following page while there is one', () => {
    expect(nextPageOf({ page: 0, totalPages: 2 })).toBe(1)
  })

  it('answers undefined on the last page and for an empty result', () => {
    expect(nextPageOf({ page: 1, totalPages: 2 })).toBeUndefined()
    expect(nextPageOf({ page: 0, totalPages: 0 })).toBeUndefined()
  })
})

describe('novelsOf', () => {
  it('answers the content of a page', () => {
    expect(novelsOf({ content: [1, 2] })).toEqual([1, 2])
  })
})
