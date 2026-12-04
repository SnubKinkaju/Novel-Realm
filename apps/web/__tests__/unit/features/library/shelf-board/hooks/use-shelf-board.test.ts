import { act, renderHook } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { useShelfBoard } from '@/features/library/shelf-board/hooks/use-shelf-board'
import { entry, novel } from '../../../../../support/library-fixtures'

const DUNE = novel(1, 'Dune')
const EMMA = novel(2, 'Emma')
const SOURCE = {
  novels: [DUNE, EMMA],
  entries: [entry(DUNE, 'READING', '2026-03-01T00:00:00Z'), entry(EMMA, 'PAUSED', '2026-01-01T00:00:00Z')],
  remainingByNovel: new Map<number, number>(),
}

describe('useShelfBoard', () => {
  it('shows every novel, newest first, until a filter applies', () => {
    const { result } = renderHook(() => useShelfBoard(SOURCE))

    expect(result.current.items.map((item) => item.novel.title)).toEqual(['Dune', 'Emma'])
    expect(result.current.filtered).toBe(false)
  })

  it('filters by status while counting every status of the search', () => {
    const { result } = renderHook(() => useShelfBoard(SOURCE))

    act(() => {
      result.current.setStatusFilter('PAUSED')
    })

    expect(result.current.items.map((item) => item.novel.title)).toEqual(['Emma'])
    expect(result.current.statusCounts.get('READING')).toBe(1)
    expect(result.current.filtered).toBe(true)
  })

  it('clears the search and the status filter together', () => {
    const { result } = renderHook(() => useShelfBoard(SOURCE))

    act(() => {
      result.current.setSearch('zzz')
      result.current.setStatusFilter('READING')
    })
    expect(result.current.items).toEqual([])

    act(() => {
      result.current.resetFilters()
    })

    expect(result.current.items).toHaveLength(2)
    expect(result.current.filtered).toBe(false)
  })
})
