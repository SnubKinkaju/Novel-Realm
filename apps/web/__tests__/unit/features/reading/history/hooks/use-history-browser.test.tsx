import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useHistoryBrowser } from '@/features/reading/history/hooks/use-history-browser'

const PAGE = { content: [], page: 0, size: 15, totalElements: 0, totalPages: 3 }

function renderBrowser() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>

  return renderHook(() => useHistoryBrowser(), { wrapper })
}

const lastUrl = () => {
  const input = vi.mocked(fetch).mock.lastCall?.[0]

  return input instanceof Request ? input.url : (input?.toString() ?? '')
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useHistoryBrowser', () => {
  it('reads the newest chapters first, then goes back to the first page when the sort or the filter changes', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>(() => Promise.resolve(Response.json(PAGE))),
    )
    const { result } = renderBrowser()

    await waitFor(() => {
      expect(result.current.data).toEqual(PAGE)
    })
    expect(lastUrl()).toContain('/api/history?sort=date&page=0&size=15')

    act(() => {
      result.current.setPage(2)
    })
    act(() => {
      result.current.setSort('novel')
    })
    expect(result.current.page).toBe(0)

    act(() => {
      result.current.setPage(1)
    })
    act(() => {
      result.current.setNovelId(4)
    })
    expect(result.current.page).toBe(0)
    await waitFor(() => {
      expect(lastUrl()).toContain('/api/history?novelId=4&sort=novel&page=0&size=15')
    })
  })
})
