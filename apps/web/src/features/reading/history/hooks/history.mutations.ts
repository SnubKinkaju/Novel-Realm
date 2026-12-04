import { useMutation, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { under } from '@/lib/api/api.query'

// The history is the reader's progress listed by date: clearing it clears that progress too. The page closes its dialog
// without waiting for the reads to refresh, as it moves to the first page, whose read starts anew.
function useInvalidateHistory(): () => void {
  const client = useQueryClient()

  return () => {
    void client.invalidateQueries(under('/api/history', '/api/progress'))
  }
}

export function useClearHistory() {
  const invalidate = useInvalidateHistory()

  return useMutation({
    mutationFn: () => call('delete', '/api/history'),
    onSuccess: invalidate,
  })
}

export function useClearNovelHistory() {
  const invalidate = useInvalidateHistory()

  return useMutation({
    mutationFn: (novelId: number) => call('delete', '/api/history/novels/{novelId}', { path: { novelId } }),
    onSuccess: invalidate,
  })
}
