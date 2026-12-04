import { useMutation, useQueryClient } from '@tanstack/react-query'
import { under } from '@/lib/api/api.query'
import { deleteMyReview, saveReview } from '../lib/reviews.service'

// The list, the summary and the reader's own review all change with a review, whatever the novel: only the novel shown
// is read again, the others are marked stale.
const REVIEW_READS = under('/api/novels/{novelId}/reviews')

/**
 * Writes the reader's review, then reads the reviews again before `onChanged`: the server orders the list and computes
 * the average, never the client.
 */
export function useSaveReview(onChanged: () => void) {
  const client = useQueryClient()

  return useMutation({
    mutationFn: saveReview,
    onSuccess: async () => {
      await client.invalidateQueries(REVIEW_READS)
      onChanged()
    },
  })
}

export function useDeleteReview(onChanged: () => void) {
  const client = useQueryClient()

  return useMutation({
    mutationFn: deleteMyReview,
    onSuccess: async () => {
      await client.invalidateQueries(REVIEW_READS)
      onChanged()
    },
  })
}
