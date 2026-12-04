import { call } from '@/lib/api/api.call'
import { ApiError } from '@/lib/api/api.error'
import type { ReviewResponse } from '@/lib/api/schema'

const NOT_FOUND = 404

export interface ReviewDraft {
  novelId: number
  rating: number
  body: string | null
}

function nullWhenMissing(error: unknown): null {
  if (error instanceof ApiError && error.status === NOT_FOUND) return null

  throw error
}

/** The reader's review of a novel, or null when the reader has not reviewed it: the API answers that with a 404. */
export function readMyReview(novelId: number, signal?: AbortSignal): Promise<ReviewResponse | null> {
  return call('get', '/api/novels/{novelId}/reviews/me', { path: { novelId }, signal }).catch(nullWhenMissing)
}

/** Writes the reader's review, or replaces it: a reader has one review per novel. */
export function saveReview({ novelId, rating, body }: ReviewDraft): Promise<ReviewResponse> {
  return call('put', '/api/novels/{novelId}/reviews', { path: { novelId }, body: { rating, body } })
}

export async function deleteMyReview(novelId: number): Promise<void> {
  await call('delete', '/api/novels/{novelId}/reviews/me', { path: { novelId } })
}
