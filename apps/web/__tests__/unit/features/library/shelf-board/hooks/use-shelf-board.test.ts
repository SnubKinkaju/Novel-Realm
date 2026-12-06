import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useShelfBoard } from '@/features/library/shelf-board/hooks/use-shelf-board'
import { clientWrapper, testQueryClient } from '../../../../../support/render-with-client'
import { stubApi } from '../../../../../support/stub-api'

function start() {
  const requests: URL[] = []

  stubApi({
    'GET /api/library/items': (url) => {
      requests.push(url)

      return { scopeTotal: 2, items: { content: [], totalElements: 1, totalPages: 1, page: 0, size: 30 }, statusCounts: { PAUSED: 1 } }
    },
  })
  const { result } = renderHook(() => useShelfBoard(7), { wrapper: clientWrapper(testQueryClient(), true) })

  return { requests, result }
}

afterEach(() => vi.unstubAllGlobals())
describe('library browse', () => {
  it('requests the selected shelf with the default sort', async () => {
    const { requests, result } = start()

    await waitFor(() => {
      expect(result.current.result.data?.scopeTotal).toBe(2)
    })
    expect(requests[0]?.searchParams.get('categoryId')).toBe('7')
    expect(requests[0]?.searchParams.get('sort')).toBe('ADDED')
  })
  it('submits the personal status as a filter', async () => {
    const { requests, result } = start()

    await act(async () => {
      await result.current.update({ status: 'PAUSED' })
    })
    await waitFor(() => {
      expect(requests.at(-1)?.searchParams.get('status')).toBe('PAUSED')
    })
  })
  it('clears text and unread filters', async () => {
    const { result } = start()

    await act(async () => {
      await result.current.update({ q: 'Dune', unread: true })
    })
    act(() => {
      result.current.reset()
    })
    await waitFor(() => {
      expect(result.current.q).toBe('')
    })
    expect(result.current.unread).toBe(false)
  })
})
