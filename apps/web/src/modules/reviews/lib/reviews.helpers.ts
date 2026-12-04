import type { PageResponseReviewResponse, ReviewResponse, ReviewSummaryResponse } from '@/lib/api/schema'
import { NO_RATING, REVIEW_BODY_MAX } from '../constants/reviews.constants'

const STARS_DESCENDING = [5, 4, 3, 2, 1] as const
const PERCENT = 100

/** One bar of the rating histogram: how many reviews gave this many stars, and their share of all reviews in percent. */
export interface RatingBar {
  star: number
  count: number
  share: number
}

export function nextPageOf(page: PageResponseReviewResponse): number | undefined {
  return page.page + 1 < page.totalPages ? page.page + 1 : undefined
}

/** The reviews of the other readers: the reader's own review is shown by its form. */
export function othersOf(reviews: ReviewResponse[], readerId: number | undefined): ReviewResponse[] {
  return reviews.filter((review) => review.userId !== readerId)
}

/** The bars of the histogram, from 5 stars down to 1; a rating no review gave has an empty bar. */
export function ratingBars(summary: ReviewSummaryResponse): RatingBar[] {
  return STARS_DESCENDING.map((star) => {
    const count = summary.distribution[String(star)] ?? 0

    return { star, count, share: summary.count > 0 ? (count / summary.count) * PERCENT : 0 }
  })
}

export function wasEdited(review: ReviewResponse): boolean {
  return review.updatedAt !== review.createdAt
}

export function clampBody(text: string): string {
  return text.slice(0, REVIEW_BODY_MAX)
}

/** The comment to send: a blank one means a rating without a comment. */
export function bodyToSend(text: string): string | null {
  const trimmed = text.trim()

  return trimmed === '' ? null : trimmed
}

export function isRated(rating: number): boolean {
  return rating > NO_RATING
}
