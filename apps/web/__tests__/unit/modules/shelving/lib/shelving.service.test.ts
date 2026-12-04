import { afterEach, describe, expect, it, vi } from 'vitest'
import { createCategoryWithNovel, shelveNovel } from '@/modules/shelving/lib/shelving.service'
import { category, entry, novel } from '../../../../support/library-fixtures'
import { stubApi, writesOf } from '../../../../support/stub-api'

const DUNE = novel(7, 'Dune')

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('shelveNovel', () => {
  it('follows a novel the reader does not follow before shelving it', async () => {
    const fetchMock = stubApi({
      'POST /api/library': entry(DUNE, 'PLAN_TO_READ'),
      'POST /api/categories/3/novels': category(3, 'Favourites', [DUNE]),
    })

    await expect(shelveNovel({ novelId: 7, categoryId: 3, inLibrary: false })).resolves.toEqual(category(3, 'Favourites', [DUNE]))
    expect(writesOf(fetchMock)).toEqual([
      { route: 'POST /api/library', body: { novelId: 7 } },
      { route: 'POST /api/categories/3/novels', body: { novelId: 7 } },
    ])
  })

  it('only shelves a novel the reader already follows', async () => {
    const fetchMock = stubApi({ 'POST /api/categories/3/novels': category(3, 'Favourites', [DUNE]) })

    await shelveNovel({ novelId: 7, categoryId: 3, inLibrary: true })

    expect(writesOf(fetchMock)).toEqual([{ route: 'POST /api/categories/3/novels', body: { novelId: 7 } }])
  })
})

describe('createCategoryWithNovel', () => {
  it('creates the shelf, then puts the novel on it', async () => {
    const fetchMock = stubApi({
      'POST /api/categories': category(4, 'To reread'),
      'POST /api/categories/4/novels': category(4, 'To reread', [DUNE]),
    })

    await createCategoryWithNovel({ name: 'To reread', novelId: 7, inLibrary: true })

    expect(writesOf(fetchMock)).toEqual([
      { route: 'POST /api/categories', body: { name: 'To reread' } },
      { route: 'POST /api/categories/4/novels', body: { novelId: 7 } },
    ])
  })
})
