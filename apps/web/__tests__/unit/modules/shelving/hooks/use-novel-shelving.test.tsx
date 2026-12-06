import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useNovelShelving } from '@/modules/shelving/hooks/use-novel-shelving'
import { filed, novel, shelfSummary, shelfRow } from '../../../../support/library-fixtures'
import { clientWrapper, testQueryClient } from '../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../support/stub-api'

const book = novel(7, 'Dune')
const item = filed(book, 'PAUSED', [3])

afterEach(() => vi.unstubAllGlobals())

function start() {
  const fetchMock = stubApi({
    'GET /api/library': [item],
    'GET /api/library/7': item,
    'GET /api/categories/summary': shelfSummary([shelfRow(3, 'Voyages')]),
    'PUT /api/library/7/categories': filed(book, 'PAUSED'),
  })
  const { result } = renderHook(() => useNovelShelving(7), { wrapper: clientWrapper(testQueryClient()) })

  return { fetchMock, result }
}

describe('shelf drafts', () => {
  it('loads checked IDs and the original version', async () => {
    const { result } = start()

    await waitFor(() => {
      expect(result.current.entry?.status).toBe('PAUSED')
    })
    await act(() => result.current.command.mutateAsync('open'))
    expect(result.current.draft?.ids).toEqual([3])
    expect(result.current.draft?.entry?.membershipVersion).toBe('entry')
  })
  it('discards a drafted shelf without writing', async () => {
    const { fetchMock, result } = start()

    await waitFor(() => {
      expect(result.current.entry?.status).toBe('PAUSED')
    })
    await act(() => result.current.command.mutateAsync('open'))
    act(() => {
      result.current.setDraft(null)
    })
    expect(writesOf(fetchMock)).toEqual([])
  })
  it('replaces the full set only when submitted', async () => {
    const { fetchMock, result } = start()

    await waitFor(() => {
      expect(result.current.entry?.status).toBe('PAUSED')
    })
    await act(() => result.current.command.mutateAsync('open'))
    act(() => {
      result.current.setDraft((draft) => (draft === null ? null : { ...draft, ids: [] }))
    })
    await act(() => result.current.command.mutateAsync('apply'))
    expect(writesOf(fetchMock)).toEqual([
      {
        route: 'PUT /api/library/7/categories',
        body: { expectedShelfVersion: 'shelves', expectedMembershipVersion: 'entry', placement: { categoryIds: [], newCategoryNames: [] } },
      },
    ])
  })
})
