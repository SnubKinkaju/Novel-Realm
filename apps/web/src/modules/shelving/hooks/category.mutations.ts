import { useMutation, useQueryClient } from '@tanstack/react-query'
import { exact } from '@/lib/api/api.query'
import {
  createCategory,
  createCategoryWithNovel,
  deleteCategory,
  removeNovelFromCategory,
  renameCategory,
  shelveNovel,
} from '../lib/shelving.service'

interface CategoryRename {
  categoryId: number
  name: string
}

interface NovelOnShelf {
  categoryId: number
  novelId: number
}

export function useCreateCategory() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: createCategory,
    onSuccess: () => client.invalidateQueries(exact('/api/categories')),
  })
}

export function useRenameCategory() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: ({ categoryId, name }: CategoryRename) => renameCategory(categoryId, name),
    onSuccess: () => client.invalidateQueries(exact('/api/categories')),
  })
}

export function useDeleteCategory() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: deleteCategory,
    onSuccess: () => client.invalidateQueries(exact('/api/categories')),
  })
}

/** Shelving may add the novel to the library first, so both are read again. */
export function useShelveNovel() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: shelveNovel,
    onSuccess: () => client.invalidateQueries(exact('/api/library', '/api/categories')),
  })
}

export function useUnshelveNovel() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: ({ categoryId, novelId }: NovelOnShelf) => removeNovelFromCategory(categoryId, novelId),
    onSuccess: () => client.invalidateQueries(exact('/api/categories')),
  })
}

export function useCreateCategoryWithNovel() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: createCategoryWithNovel,
    onSuccess: () => client.invalidateQueries(exact('/api/library', '/api/categories')),
  })
}
