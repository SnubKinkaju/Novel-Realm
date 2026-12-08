import { useMutation, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { under } from '@/lib/api/api.query'

export function useReaderEvents(novelId: number) {
  const client = useQueryClient()
  const event = useMutation({
    scope: { id: `reader-${String(novelId)}` },
    mutationFn: ({ chapterId, finish }: { chapterId: number; finish: boolean }) =>
      finish
        ? call('put', '/api/progress/chapters/{chapterId}/finish', { path: { chapterId } })
        : call('put', '/api/progress/chapters/{chapterId}/open', { path: { chapterId } }),
    onSuccess: () => client.invalidateQueries(under('/api/progress', '/api/history', '/api/stats')),
  })

  return event.mutate
}
