import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import type { PageResponseReviewResponse, ReviewResponse, ReviewSummaryResponse } from '@/lib/api/schema'
import { othersOf } from '../lib/reviews.helpers'
import { myReviewQuery, reviewPagesQuery, reviewSummaryQuery } from './reviews.queries'

function contentOf(page: PageResponseReviewResponse): ReviewResponse[] {
  return page.content
}

export interface NovelReviews {
  summary: ReviewSummaryResponse | undefined
  /** The reader's review, or null when the reader has none or it is still on its way. */
  myReview: ReviewResponse | null
  /** The other readers' reviews loaded so far, or undefined before the first page. */
  others: ReviewResponse[] | undefined
  /** How many other readers reviewed the novel, loaded or not. */
  othersCount: number
  hasMore: boolean
  loadingMore: boolean
  /** The first failure of the three reads, the next page included. */
  error: Error | null
  loadMore: () => void
}

export function useNovelReviews(novelId: number, readerId: number | undefined): NovelReviews {
  const summary = useQuery(reviewSummaryQuery(novelId))
  const mine = useQuery(myReviewQuery(novelId))
  const pages = useInfiniteQuery(reviewPagesQuery(novelId))

  const myReview = mine.data ?? null
  const loaded = pages.data?.pages
  const total = loaded?.[0]?.totalElements ?? 0

  return {
    summary: summary.data,
    myReview,
    others: loaded === undefined ? undefined : othersOf(loaded.flatMap(contentOf), readerId),
    othersCount: myReview === null ? total : total - 1,
    hasMore: pages.hasNextPage,
    loadingMore: pages.isFetchingNextPage,
    error: summary.error ?? mine.error ?? pages.error,
    loadMore: () => {
      if (pages.hasNextPage && !pages.isFetchingNextPage) void pages.fetchNextPage()
    },
  }
}
