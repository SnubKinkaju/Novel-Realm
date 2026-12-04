import { act, renderHook, waitFor } from '@testing-library/react'
import { withNuqsTestingAdapter, type UrlUpdateEvent } from 'nuqs/adapters/testing'
import { describe, expect, it, vi } from 'vitest'
import { useExplorerFilters } from '@/features/catalog/explorer/hooks/use-explorer-filters'

function renderFilters(searchParams: string) {
  const onUrlUpdate = vi.fn<(event: UrlUpdateEvent) => void>()
  const view = renderHook(() => useExplorerFilters(), { wrapper: withNuqsTestingAdapter({ searchParams, onUrlUpdate, hasMemory: true }) })

  return { view, onUrlUpdate }
}

function lastUpdate(onUrlUpdate: ReturnType<typeof renderFilters>['onUrlUpdate']): UrlUpdateEvent | undefined {
  return onUrlUpdate.mock.calls.at(-1)?.[0]
}

describe('useExplorerFilters', () => {
  it('reads the search, filters and sort of the URL, the search trimmed', () => {
    const { view } = renderFilters('?q=%20dragon%20&genreId=3&status=COMPLETED&sort=title')

    expect(view.result.current.filters).toEqual({ search: 'dragon', genreId: 3, status: 'COMPLETED', sort: 'title' })
  })

  it('falls back to no filter and the recent sort on missing or unknown values', () => {
    const { view } = renderFilters('?genreId=abc&status=LOST&sort=random')

    expect(view.result.current.filters).toEqual({ search: '', genreId: null, status: '', sort: 'recent' })
  })

  it('writes the search in place, and pushes a filter as a step of the history', async () => {
    const { view, onUrlUpdate } = renderFilters('')

    act(() => {
      view.result.current.setSearch('dragon')
    })
    await waitFor(() => {
      expect(lastUpdate(onUrlUpdate)?.queryString).toBe('?q=dragon')
    })
    expect(lastUpdate(onUrlUpdate)?.options.history).toBe('replace')

    act(() => {
      view.result.current.setStatus('ONGOING')
    })
    await waitFor(() => {
      expect(lastUpdate(onUrlUpdate)?.queryString).toBe('?q=dragon&status=ONGOING')
    })
    expect(lastUpdate(onUrlUpdate)?.options.history).toBe('push')
  })

  it('leaves the default sort out of the URL', async () => {
    const { view, onUrlUpdate } = renderFilters('?sort=title')

    act(() => {
      view.result.current.setSort('recent')
    })
    await waitFor(() => {
      expect(lastUpdate(onUrlUpdate)?.queryString).toBe('')
    })
  })

  it('clears the search and the filters, and keeps the sort', async () => {
    const { view, onUrlUpdate } = renderFilters('?q=dragon&genreId=3&status=ONGOING&sort=title')

    act(() => {
      view.result.current.clearFilters()
    })
    await waitFor(() => {
      expect(lastUpdate(onUrlUpdate)?.queryString).toBe('?sort=title')
    })
  })
})
