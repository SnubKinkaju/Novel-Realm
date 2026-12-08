import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { call } from '@/lib/api/api.call'
import { under } from '@/lib/api/api.query'
import type { LibraryItemResponse } from '@/lib/api/schema'
import { applyBatch, type BatchCommand } from '../lib/selection.service'

export function useLibrarySelection(items: readonly LibraryItemResponse[], close: () => void) {
  const client = useQueryClient()
  const [snapshot, setSnapshot] = useState(items)
  const [picked, setPicked] = useState<ReadonlySet<number>>(new Set())
  const [changes, setChanges] = useState<ReadonlyMap<number, boolean>>(new Map())

  const [step, setStep] = useState<'choose' | 'file' | 'remove'>('choose')
  const selected = snapshot.filter((item) => picked.has(item.novel.id))
  const preview = useMutation({
    mutationFn: () => call('post', '/api/progress/novels/mark-read/preview', { body: { novelIds: selected.map((item) => item.novel.id) } }),
  })
  const command = useMutation({
    mutationFn: async (value: BatchCommand) => {
      await applyBatch(selected, value)
    },
    onSuccess: async () => {
      await client.invalidateQueries(under('/api/library', '/api/categories', '/api/progress'))
      close()
    },
    onError: () => client.invalidateQueries(under('/api/library', '/api/categories', '/api/progress')),
  })

  function reload() {
    setSnapshot(items)
    setPicked(new Set(items.filter((item) => picked.has(item.novel.id)).map((item) => item.novel.id)))
    setChanges(new Map())
    setStep('choose')
    preview.reset()
    command.reset()
  }

  return { snapshot, picked, setPicked, changes, setChanges, selected, step, setStep, preview, command, reload }
}
