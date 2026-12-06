import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { ApiError } from '@/lib/api/api.error'
import { under } from '@/lib/api/api.query'
import { filingRequest, matchesPlacement, placementNotice, type FilingDraft } from '../lib/shelving.helpers'
import { addToLibrary, replaceShelves } from '../lib/shelving.service'
import { filingQuery, libraryEntriesQuery, shelfSummaryQuery } from './shelving.queries'

async function readDraft(client: QueryClient, novelId: number): Promise<FilingDraft> {
  const [summary, entry] = await Promise.all([
    client.query({ ...shelfSummaryQuery, staleTime: 0 }),
    client.query({ ...filingQuery(novelId), staleTime: 0 }).catch((error: unknown) => {
      if (error instanceof ApiError && error.status === 404) return undefined

      throw error
    }),
  ])

  return { summary, entry, ids: entry?.categoryIds ?? [], names: [] }
}

function saveFiling(client: QueryClient, novelId: number, draft: FilingDraft | null) {
  const save = draft?.entry === undefined ? addToLibrary : replaceShelves

  return save(novelId, filingRequest(draft)).catch(async (error: unknown) => {
    if (!(error instanceof TypeError)) throw error
    const restored = await readDraft(client, novelId)

    if (restored.entry !== undefined && matchesPlacement(draft, restored)) return restored.entry

    throw error
  })
}

function conflictCode(error: unknown) {
  return error instanceof ApiError && error.status === 409 ? error.code : undefined
}

export function useNovelShelving(novelId: number) {
  const client = useQueryClient()
  const entries = useQuery(libraryEntriesQuery)
  const entry = entries.data?.find((item) => item.novel.id === novelId)

  const [draft, setDraft] = useState<FilingDraft | null>(null)
  const [notice, setNotice] = useState('')
  const refresh = () => client.invalidateQueries(under('/api/library', '/api/categories', '/api/progress/resume'))

  async function open() {
    setDraft(await readDraft(client, novelId))
  }

  const command = useMutation({
    mutationFn: async (action: 'open' | 'add' | 'apply') => {
      setNotice('')

      if (action === 'open') return open()
      const saved = await saveFiling(client, novelId, draft)

      setDraft(null)
      const summary =
        saved.categoryIds.length === 0 ? undefined : await client.query({ ...shelfSummaryQuery, staleTime: 0 }).catch(() => draft?.summary)

      setNotice(placementNotice(saved.categoryIds, summary))
    },
    onError: async (error) => {
      const code = conflictCode(error)

      if (code === 'CATEGORY_SELECTION_REQUIRED' || code === 'STALE_SELECTION') {
        await open()

        if (code === 'STALE_SELECTION') setNotice('La sélection a changé. Vérifiez les étagères.')
      }
    },
    onSettled: refresh,
  })
  const error = conflictCode(command.error) === undefined ? command.error : null

  return { entry, draft, setDraft, notice, setNotice, command, refresh, error }
}
