import { call } from '@/lib/api/api.call'
import type { LibraryItemResponse } from '@/lib/api/schema'

export type BatchCommand = { kind: 'file'; changes: ReadonlyMap<number, boolean> } | { kind: 'mark'; version: string } | { kind: 'remove' }

export function applyBatch(selected: readonly LibraryItemResponse[], command: BatchCommand) {
  const entries = selected.map((item) => ({ novelId: item.novel.id, membershipVersion: item.membershipVersion }))

  if (command.kind === 'remove') return call('put', '/api/library/batch/removals', { body: { entries } })

  if (command.kind === 'mark') {
    return call('put', '/api/progress/novels/mark-read', {
      body: {
        novelIds: entries.map((item) => item.novelId),
        version: command.version,
      },
    })
  }

  const changes = [...command.changes]

  return call('put', '/api/library/batch/categories', {
    body: {
      entries,
      presentCategoryIds: changes.filter(([, state]) => state).map(([id]) => id),
      absentCategoryIds: changes.filter(([, state]) => !state).map(([id]) => id),
    },
  })
}
