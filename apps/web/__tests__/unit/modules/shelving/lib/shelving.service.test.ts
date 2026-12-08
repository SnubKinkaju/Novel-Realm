import { afterEach, describe, expect, it, vi } from 'vitest'
import { addToLibrary, createCategory, replaceShelves } from '@/modules/shelving/lib/shelving.service'
import { filed, novel, shelfRow } from '../../../../support/library-fixtures'
import { stubApi, writesOf } from '../../../../support/stub-api'

const book = novel(7, 'Dune')

afterEach(() => vi.unstubAllGlobals())

describe('library final-state commands', () => {
  it('lets the account choose an initial destination', async () => {
    const fetchMock = stubApi({ 'PUT /api/library/7': filed(book) })

    await addToLibrary(7)
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/library/7', body: {} }])
  })
  it('sends one complete versioned placement including draft names', async () => {
    const fetchMock = stubApi({ 'PUT /api/library/7/categories': filed(book, 'PAUSED', [4]) })
    const body = {
      placement: { categoryIds: [4], newCategoryNames: ['Voyages'] },
      expectedMembershipVersion: 'entry',
      expectedShelfVersion: 'shelves',
    }

    await replaceShelves(7, body)
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/library/7/categories', body }])
  })
  it('looks up or creates a named shelf in the same account', async () => {
    const fetchMock = stubApi({ 'PUT /api/categories/by-name': shelfRow(4, 'Voyages') })

    expect((await createCategory('Voyages', 'shelves')).id).toBe(4)
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/categories/by-name', body: { expectedShelfVersion: 'shelves' } }])
  })
})
