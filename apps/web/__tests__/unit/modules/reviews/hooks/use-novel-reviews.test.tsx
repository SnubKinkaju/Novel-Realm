import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useNovelReviews } from '@/modules/reviews/hooks/use-novel-reviews'
import { reader, requestUrl, review, reviewPage, summaryOf } from '../../../../support/review-fixtures'
import { clientWrapper, testQueryClient } from '../../../../support/render-with-client'
import { stubApi, type StubAnswers } from '../../../../support/stub-api'

const ALICE = reader(1, 'Alice')
const BRUNO = reader(2, 'Bruno')
const CLARA = reader(3, 'Clara')

const MINE = review(10, ALICE, 4)
const BRUNOS = review(11, BRUNO, 5)
const CLARAS = review(12, CLARA, 2)

afterEach(() => {
  vi.unstubAllGlobals()
})

function renderReviews(answers: StubAnswers) {
  const fetchMock = stubApi(answers)
  const { result } = renderHook(() => useNovelReviews(7, ALICE.id), { wrapper: clientWrapper(testQueryClient()) })

  return { fetchMock, result }
}

describe('useNovelReviews', () => {
  it("separates the reader's review from the others and counts the others", async () => {
    const { result } = renderReviews({
      'GET /api/novels/7/reviews': reviewPage([MINE, BRUNOS]),
      'GET /api/novels/7/reviews/me': MINE,
      'GET /api/novels/7/reviews/summary': summaryOf([MINE, BRUNOS]),
    })

    await waitFor(() => {
      expect(result.current.others).toEqual([BRUNOS])
    })
    expect(result.current.myReview).toEqual(MINE)
    expect(result.current.othersCount).toBe(1)
    expect(result.current.summary?.count).toBe(2)
    expect(result.current.hasMore).toBe(false)
  })

  it('appends the next page to the reviews already loaded', async () => {
    const pages = [reviewPage([BRUNOS], 0, 2, 2), reviewPage([CLARAS], 1, 2, 2)]
    let served = 0
    const { fetchMock, result } = renderReviews({
      'GET /api/novels/7/reviews': () => pages[served++] ?? null,
      'GET /api/novels/7/reviews/summary': summaryOf([BRUNOS, CLARAS]),
    })

    await waitFor(() => {
      expect(result.current.hasMore).toBe(true)
    })
    act(() => {
      result.current.loadMore()
    })

    await waitFor(() => {
      expect(result.current.others).toEqual([BRUNOS, CLARAS])
    })
    expect(result.current.hasMore).toBe(false)
    expect(result.current.myReview).toBeNull()
    expect(fetchMock.mock.calls.map(([input]) => requestUrl(input).searchParams.get('page'))).toContain('1')
  })

  it('reports the failure of a read', async () => {
    const { result } = renderReviews({
      'GET /api/novels/7/reviews': reviewPage([]),
      'GET /api/novels/7/reviews/me': MINE,
    })

    await waitFor(() => {
      expect(result.current.error?.message).toBe('No answer for GET /api/novels/7/reviews/summary')
    })
  })
})
