import { useMutation, useQueryClient } from '@tanstack/react-query'
import { under } from '@/lib/api/api.query'
import { createCategory, deleteCategory, renameCategory } from '../lib/shelving.service'
import { shelfSummaryQuery } from './shelving.queries'

export function useCreateCategory() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: async (name: string) => {
      const shelves = await client.query(shelfSummaryQuery)

      return createCategory(name, shelves.shelfVersion)
    },
    onSettled: () => client.invalidateQueries(under('/api/categories')),
  })
}

export function useRenameCategory() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: ({ categoryId, name }: { categoryId: number; name: string }) => renameCategory(categoryId, name),
    onSettled: () => client.invalidateQueries(under('/api/categories', '/api/library')),
  })
}

export function useDeleteCategory() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: deleteCategory,
    onSettled: () => client.invalidateQueries(under('/api/categories', '/api/library')),
  })
}
