import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useProgressSummary } from '@/modules/reading-progress/progress/hooks/use-progress-summary'

function renderSummary() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>

  return renderHook(() => useProgressSummary(), { wrapper })
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useProgressSummary', () => {
  it('gives the chapters left in each novel', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json([{ novelId: 7, totalChapters: 12, readChapters: 2 }])))
    const { result } = renderSummary()

    await waitFor(() => {
      expect(result.current.remainingByNovel.get(7)).toBe(10)
    })
  })

  it('shows no badge when the summary cannot be read', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({ message: 'down' }, { status: 500 })))
    const { result } = renderSummary()

    await waitFor(() => {
      expect(fetch).toHaveBeenCalledOnce()
    })
    expect(result.current.remainingByNovel.size).toBe(0)
  })
})
