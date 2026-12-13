import type { PageResponseReviewResponse, ReviewResponse, ReviewSummaryResponse, UserResponse } from '@/lib/api/schema'

const CREATED_AT = '2026-03-01T10:00:00Z'

export function reader(id: number, pseudo: string): UserResponse {
  return {
    id,
    pseudo,
    admin: false,
    avatarUrl: null,
    bannerUrl: null,
    bio: null,
    createdAt: CREATED_AT,
    email: `${pseudo.toLowerCase()}@example.com`,
    preferences: null,
    provider: 'LOCAL',
    language: null,
  }
}

export function review(id: number, author: UserResponse, rating: number, body: string | null = null): ReviewResponse {
  return {
    id,
    userId: author.id,
    pseudo: author.pseudo,
    avatarUrl: author.avatarUrl,
    rating,
    body,
    createdAt: CREATED_AT,
    updatedAt: CREATED_AT,
  }
}

export function reviewPage(
  content: ReviewResponse[],
  page = 0,
  totalPages = 1,
  totalElements = content.length,
): PageResponseReviewResponse {
  return { content, page, size: 10, totalPages, totalElements }
}

export function summaryOf(reviews: ReviewResponse[]): ReviewSummaryResponse {
  const distribution: Record<string, number> = { '1': 0, '2': 0, '3': 0, '4': 0, '5': 0 }

  for (const { rating } of reviews) distribution[String(rating)] = (distribution[String(rating)] ?? 0) + 1

  const total = reviews.reduce((sum, { rating }) => sum + rating, 0)

  return { count: reviews.length, average: reviews.length === 0 ? 0 : total / reviews.length, distribution }
}

export function requestUrl(input: RequestInfo | URL): URL {
  if (input instanceof Request) return new URL(input.url)

  return typeof input === 'string' ? new URL(input) : input
}
