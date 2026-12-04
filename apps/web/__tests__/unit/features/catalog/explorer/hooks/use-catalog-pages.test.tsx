import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useCatalogPages } from '@/features/catalog/explorer/hooks/use-catalog-pages'

const TOTAL_PAGES = 2

function novel(id: number) {
  return {
    id,
    title: `Novel ${String(id)}`,
    author: 'Author',
    description: '',
    coverImageUrl: null,
    status: 'ONGOING',
    createdAt: '2026-01-01T00:00:00Z',
  }
}

function pageAnswer(page: number) {
  return Response.json({ content: [novel(page * 10 + 1)], page, size: 24, totalElements: 2, totalPages: TOTAL_PAGES })
}

function renderPages(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  vi.stubGlobal('fetch', fetchMock)
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>

  return renderHook(() => useCatalogPages({ q: 'dragon', sort: 'recent' }), { wrapper })
}

function requestedUrl(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>, call: number): string {
  const input = fetchMock.mock.calls[call]?.[0]

  return typeof input === 'string' ? input : ''
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useCatalogPages', () => {
  it('reads the first page of the search, then appends the next one', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValueOnce(pageAnswer(0)).mockResolvedValueOnce(pageAnswer(1))
    const view = renderPages(fetchMock)

    await waitFor(() => {
      expect(view.result.current.novels?.map((item) => item.id)).toEqual([1])
    })
    expect(requestedUrl(fetchMock, 0)).toContain('/api/novels?q=dragon&sort=recent&page=0&size=24')
    expect(view.result.current.total).toBe(2)
    expect(view.result.current.hasMore).toBe(true)

    act(() => {
      view.result.current.loadMore()
    })

    await waitFor(() => {
      expect(view.result.current.novels?.map((item) => item.id)).toEqual([1, 11])
    })
    expect(requestedUrl(fetchMock, 1)).toContain('page=1')
    expect(view.result.current.hasMore).toBe(false)
  })

  it('keeps the novels shown when a next page fails, and offers the failure for a retry', async () => {
    const fetchMock = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(pageAnswer(0))
      .mockResolvedValueOnce(Response.json({ message: 'Service indisponible' }, { status: 503 }))
    const view = renderPages(fetchMock)

    await waitFor(() => {
      expect(view.result.current.novels).toHaveLength(1)
    })
    act(() => {
      view.result.current.loadMore()
    })

    await waitFor(() => {
      expect(view.result.current.pagingError?.message).toBe('Service indisponible')
    })
    expect(view.result.current.novels).toHaveLength(1)
  })

  it('loads a page once however often it is asked while on its way', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValueOnce(pageAnswer(0)).mockResolvedValueOnce(pageAnswer(1))
    const view = renderPages(fetchMock)

    await waitFor(() => {
      expect(view.result.current.hasMore).toBe(true)
    })
    act(() => {
      view.result.current.loadMore()
      view.result.current.loadMore()
    })

    await waitFor(() => {
      expect(view.result.current.novels).toHaveLength(2)
    })
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('reports a failed first page, which a retry reads again', async () => {
    const fetchMock = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(Response.json({ message: 'Erreur interne' }, { status: 500 }))
      .mockResolvedValueOnce(pageAnswer(0))
    const view = renderPages(fetchMock)

    await waitFor(() => {
      expect(view.result.current.error?.message).toBe('Erreur interne')
    })
    expect(view.result.current.novels).toBeUndefined()

    act(() => {
      view.result.current.retry()
    })

    await waitFor(() => {
      expect(view.result.current.novels).toHaveLength(1)
    })
  })
})
