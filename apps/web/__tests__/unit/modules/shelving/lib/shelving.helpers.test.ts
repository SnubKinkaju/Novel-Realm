import { describe, expect, it } from 'vitest'
import { categoryIdsHolding } from '@/modules/shelving/lib/shelving.helpers'
import { category, novel } from '../../../../support/library-fixtures'

describe('categoryIdsHolding', () => {
  it('names the shelves that hold the novel, and those only', () => {
    const dune = novel(7, 'Dune')
    const shelves = [category(1, 'Favourites', [dune]), category(2, 'Empty'), category(3, 'Classics', [novel(8, 'Emma'), dune])]

    expect(categoryIdsHolding(shelves, 7)).toEqual(new Set([1, 3]))
  })
})
