import { useMutation, useQueryClient } from '@tanstack/react-query'
import { exact } from '@/lib/api/api.query'
import type { ReadingStatus } from '@/lib/api/schema'
import { addToLibrary, changeReadingStatus, removeFromLibrary } from '../lib/shelving.service'

interface StatusChange {
  novelId: number
  status: ReadingStatus
}

export function useAddToLibrary() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: addToLibrary,
    onSuccess: () => client.invalidateQueries(exact('/api/library')),
  })
}

export function useChangeReadingStatus() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: ({ novelId, status }: StatusChange) => changeReadingStatus(novelId, status),
    onSuccess: () => client.invalidateQueries(exact('/api/library')),
  })
}

/** The API also takes the novel off every shelf, so the shelves are read again too. */
export function useRemoveFromLibrary() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: removeFromLibrary,
    onSuccess: () => client.invalidateQueries(exact('/api/library', '/api/categories')),
  })
}
