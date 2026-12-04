import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useChapterFavorites } from '@/modules/reading-progress/favorites/hooks/use-chapter-favorites'

const favorite = (chapterId: number) => ({
  chapterId,
  novelId: 7,
  chapterNumber: chapterId,
  title: 'Un titre',
  favoritedAt: '2026-11-01T10:00:00Z',
})

function renderFavorites() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>

  return renderHook(() => useChapterFavorites(7), { wrapper })
}

/** A fetch whose bookmark writes wait until `release` is called, so that the test sees the star before the answer. */
function stubApi(writeAnswer: () => Response) {
  let release: () => void = () => undefined
  const written = new Promise<void>((resolve) => {
    release = resolve
  })

  vi.stubGlobal(
    'fetch',
    vi.fn<typeof fetch>(async (_input, init) => {
      if ((init?.method ?? 'GET') === 'GET') return Response.json([favorite(1)])
      await written

      return writeAnswer()
    }),
  )

  return () => {
    release()
  }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useChapterFavorites', () => {
  it('flips the star at once and keeps it once the API confirms', async () => {
    const release = stubApi(() => Response.json(favorite(2)))
    const { result } = renderFavorites()

    await waitFor(() => {
      expect(result.current.loaded).toBe(true)
    })
    act(() => {
      result.current.toggleFavorite(2)
    })
    await waitFor(() => {
      expect(result.current.favoriteIds.has(2)).toBe(true)
    })
    release()
    await waitFor(() => {
      expect(fetch).toHaveBeenCalledTimes(2)
    })

    expect(result.current.favoriteIds.has(2)).toBe(true)
  })

  it('flips the star back when the API refuses', async () => {
    const release = stubApi(() => Response.json({ message: 'Refusé' }, { status: 500 }))
    const { result } = renderFavorites()

    await waitFor(() => {
      expect(result.current.loaded).toBe(true)
    })
    act(() => {
      result.current.toggleFavorite(1)
    })
    await waitFor(() => {
      expect(result.current.favoriteIds.has(1)).toBe(false)
    })
    release()

    await waitFor(() => {
      expect(result.current.favoriteIds.has(1)).toBe(true)
    })
  })
})
