import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { call } from '@/lib/api/api.call'
import { exact } from '@/lib/api/api.query'
import type { ChapterViewRequest } from '@/lib/api/schema'
import { INHERITED_VIEW, STANDARD_VIEW } from '../lib/chapter-view.helpers'
import { novelReadingQueries } from './novel-reading.queries'

export function useChapterSettings(novelId: number) {
  const client = useQueryClient()
  const query = useQuery(novelReadingQueries.view(novelId))
  const [account, setAccount] = useState(false)

  const write = useMutation({
    mutationFn: ({ body, forAccount }: { body: ChapterViewRequest; forAccount: boolean }) =>
      forAccount
        ? call('put', '/api/reading/chapter-list/default', { body })
        : call('put', '/api/reading/novels/{novelId}/chapter-list', { path: { novelId }, body }),
    onSuccess: () => client.invalidateQueries(exact('/api/reading/novels/{novelId}/chapter-list')),
  })
  const value = (account ? query.data?.account : query.data?.effective) ?? STANDARD_VIEW
  const stored = (account ? query.data?.account : query.data?.overrides) ?? INHERITED_VIEW

  return {
    value,
    account,
    customView: Object.values(query.data?.overrides ?? INHERITED_VIEW).some((field) => field !== null),
    setAccount,
    busy: query.data === undefined || write.isPending,
    error: query.isError || write.isError,
    retry: () => {
      if (write.isError) write.mutate(write.variables)
      else void query.refetch()
    },
    change: (patch: Partial<ChapterViewRequest>) => {
      write.mutate({ body: { ...stored, ...patch }, forAccount: account })
    },
    reset: () => {
      write.mutate({ body: INHERITED_VIEW, forAccount: account })
    },
  }
}
