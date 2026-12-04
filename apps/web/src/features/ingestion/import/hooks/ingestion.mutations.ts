import { useMutation, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { exact } from '@/lib/api/api.query'

// A launch shows in the live monitor at once, rather than at its next poll.
function useRefreshStatus(): () => void {
  const client = useQueryClient()

  return () => {
    void client.invalidateQueries(exact('/api/admin/ingestion/status'))
  }
}

/** Imports one novel from the source, or completes it; the API queues the work and answers at once. */
export function useImportNovel() {
  const refreshStatus = useRefreshStatus()

  return useMutation({
    mutationFn: (slug: string) => call('post', '/api/admin/ingestion/novels/{slug}', { path: { slug } }),
    onSuccess: refreshStatus,
  })
}

/** Starts a full synchronisation cycle: discovery of new novels and update of the known ones. */
export function useTriggerSync() {
  const refreshStatus = useRefreshStatus()

  return useMutation({
    mutationFn: () => call('post', '/api/admin/ingestion/sync'),
    onSuccess: refreshStatus,
  })
}
