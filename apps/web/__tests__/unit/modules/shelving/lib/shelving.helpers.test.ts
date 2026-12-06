import { describe, expect, it } from 'vitest'
import { filingRequest, placementNotice } from '@/modules/shelving/lib/shelving.helpers'
import { filed, novel, shelfRow, shelfSummary } from '../../../../support/library-fixtures'

const summary = shelfSummary([shelfRow(3, 'Voyages'), shelfRow(8, 'Favoris')])

describe('filing a novel', () => {
  it('distinguishes the default from an explicitly empty placement', () => {
    expect(filingRequest(null)).toEqual({})
    expect(filingRequest({ summary, entry: undefined, ids: [], names: [] }).placement).toEqual({ categoryIds: [], newCategoryNames: [] })
  })
  it('keeps the original base version while drafting a shelf', () => {
    const entry = filed(novel(2, 'Emma'))

    expect(filingRequest({ summary, entry, ids: [8], names: ['Hiver'] })).toEqual({
      expectedMembershipVersion: entry.membershipVersion,
      expectedShelfVersion: summary.shelfVersion,
      placement: { categoryIds: [8], newCategoryNames: ['Hiver'] },
    })
  })
  it('shows the saved placement even when the summary is unavailable', () => {
    expect(placementNotice([8, 3], summary)).toBe('Voyages, Favoris')
    expect(placementNotice([3])).toBe('Roman rangé')
    expect(placementNotice([])).toBe('Sans étagère')
  })
})
