import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useNovelProgress } from '@/modules/reading-progress/progress/hooks/use-novel-progress'

const NOVEL = 7

const progress = (chapterId: number, read: boolean, scrollPosition = 0) => ({
  chapterId,
  read,
  scrollPosition,
  readAt: '2026-11-01T10:00:00Z',
})

function renderProgress() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>

  return renderHook(() => useNovelProgress(NOVEL), { wrapper })
}

const urlOf = (input: RequestInfo | URL): string => (input instanceof Request ? input.url : input.toString())

function answer(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const url = urlOf(input)
  const body: unknown = typeof init?.body === 'string' ? JSON.parse(init.body) : null

  if (url.endsWith(`/api/progress/novels/${String(NOVEL)}`)) {
    return Promise.resolve(Response.json([progress(1, true), progress(2, false, 30)]))
  }

  if (url.endsWith('/api/progress/chapters/batch')) {
    return Promise.resolve(Response.json([progress(2, true), progress(3, true)]))
  }

  if (url.endsWith('/position')) {
    return Promise.resolve(Response.json(progress(2, false, (body as { percent: number }).percent)))
  }

  return Promise.resolve(Response.json(progress(2, (body as { read: boolean }).read)))
}

const requests = () => vi.mocked(fetch).mock.calls.map(([input, init]) => `${init?.method ?? 'GET'} ${urlOf(input)}`)

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn<typeof fetch>(answer))
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useNovelProgress', () => {
  it('reads the progress of the novel', async () => {
    const { result } = renderProgress()

    expect(result.current.loaded).toBe(false)
    await waitFor(() => {
      expect(result.current.loaded).toBe(true)
    })
    expect([...result.current.readIds]).toEqual([1])
    expect(result.current.progressById.get(2)?.scrollPosition).toBe(30)
  })

  it('takes the answer of each write in without reading the novel again', async () => {
    const { result } = renderProgress()

    await waitFor(() => {
      expect(result.current.loaded).toBe(true)
    })
    act(() => {
      result.current.setRead(2, true)
    })
    await waitFor(() => {
      expect(result.current.readIds.has(2)).toBe(true)
    })
    await act(() => result.current.setReadBatch([2, 3], true))
    act(() => {
      result.current.savePosition(2, 55)
    })
    await waitFor(() => {
      expect(result.current.progressById.get(2)?.scrollPosition).toBe(55)
    })

    expect([...result.current.readIds].sort()).toEqual([1, 3])
    expect(requests().filter((request) => request.startsWith('GET'))).toHaveLength(1)
  })

  it('sends no request for an empty selection', async () => {
    const { result } = renderProgress()

    await waitFor(() => {
      expect(result.current.loaded).toBe(true)
    })
    await act(() => result.current.setReadBatch([], true))

    expect(requests()).toHaveLength(1)
  })
})
