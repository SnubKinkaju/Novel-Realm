import { infiniteQueryOptions, queryOptions } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { readOptions } from '@/lib/api/api.query'
import { REVIEW_PAGE_SIZE } from '../constants/reviews.constants'
import { nextPageOf } from '../lib/reviews.helpers'
import { readMyReview } from '../lib/reviews.service'

const REVIEWS_PATH = '/api/novels/{novelId}/reviews'
const MY_REVIEW_PATH = '/api/novels/{novelId}/reviews/me'

export const reviewSummaryQuery = (novelId: number) => readOptions('/api/novels/{novelId}/reviews/summary', { path: { novelId } })

/**
 * The reader's review of a novel, or null when there is none. Its key has the shape of `readOptions`, so that an
 * invalidation of every review read reaches it.
 */
export const myReviewQuery = (novelId: number) =>
  queryOptions({
    queryKey: ['api', 'get', MY_REVIEW_PATH, { path: { novelId } }] as const,
    queryFn: ({ signal }) => readMyReview(novelId, signal),
  })

/** The reviews of a novel, newest first, page after page. Its key extends the shape of `readOptions` too. */
export const reviewPagesQuery = (novelId: number) =>
  infiniteQueryOptions({
    queryKey: ['api', 'get', REVIEWS_PATH, { path: { novelId } }, 'pages'] as const,
    queryFn: ({ pageParam, signal }) =>
      call('get', REVIEWS_PATH, { path: { novelId }, query: { page: pageParam, size: REVIEW_PAGE_SIZE }, signal }),
    initialPageParam: 0,
    getNextPageParam: nextPageOf,
  })
