import { useMutation, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { under } from '@/lib/api/api.query'

interface ChapterBatch {
  ids: number[]
  enabled: boolean
  bookmark: boolean
}

interface BatchFeedback {
  onSuccess: (ids: number[]) => void
  onError: () => void
}

export function useChapterBatches(novelId: number) {
  const client = useQueryClient()
  const mutation = useMutation({
    mutationFn: ({ ids, enabled, bookmark }: ChapterBatch) => {
      const body = { enabledIds: enabled ? ids : [], disabledIds: enabled ? [] : ids }
      const path = { novelId }

      return bookmark
        ? call('put', '/api/reading/novels/{novelId}/chapters/bookmarks', { path, body })
        : call('put', '/api/reading/novels/{novelId}/chapters/read', { path, body })
    },
    onSuccess: () => client.invalidateQueries(under('/api/progress', '/api/favorites', '/api/history', '/api/stats')),
  })

  return (batch: ChapterBatch, feedback: BatchFeedback) => {
    mutation.mutate(batch, feedback)
  }
}
