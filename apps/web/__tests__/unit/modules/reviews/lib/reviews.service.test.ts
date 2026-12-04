import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/lib/api/api.error'
import { readMyReview, saveReview } from '@/modules/reviews/lib/reviews.service'
import { reader, review } from '../../../../support/review-fixtures'
import { stubApi, writesOf } from '../../../../support/stub-api'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('readMyReview', () => {
  it("reads the reader's review of the novel", async () => {
    const mine = review(3, reader(1, 'Alice'), 4)

    stubApi({ 'GET /api/novels/7/reviews/me': mine })

    await expect(readMyReview(7)).resolves.toEqual(mine)
  })

  it('reads a missing review as none: the API answers 404 when the reader has not reviewed the novel', async () => {
    stubApi({})

    await expect(readMyReview(7)).resolves.toBeNull()
  })

  it('lets any other failure through', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({ message: 'Panne' }, { status: 500 })))

    await expect(readMyReview(7)).rejects.toBeInstanceOf(ApiError)
  })
})

describe('saveReview', () => {
  it('puts the rating and the comment of the novel', async () => {
    const fetchMock = stubApi({ 'PUT /api/novels/7/reviews': review(3, reader(1, 'Alice'), 5, 'Superbe') })

    await saveReview({ novelId: 7, rating: 5, body: 'Superbe' })

    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/novels/7/reviews', body: { rating: 5, body: 'Superbe' } }])
  })
})
