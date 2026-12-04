import { useQuery } from '@tanstack/react-query'
import type { CategoryDetailResponse, ReadingStatus } from '@/lib/api/schema'
import { categoryIdsHolding } from '../lib/shelving.helpers'
import { useCreateCategoryWithNovel, useShelveNovel, useUnshelveNovel } from './category.mutations'
import { useAddToLibrary, useChangeReadingStatus, useRemoveFromLibrary } from './library-entry.mutations'
import { categoriesQuery, libraryEntriesQuery } from './shelving.queries'

const NO_CATEGORIES: CategoryDetailResponse[] = []

export interface NovelShelving {
  inLibrary: boolean
  status: ReadingStatus | undefined
  categories: CategoryDetailResponse[]
  /** The shelves that already hold the novel. */
  shelvedIn: Set<number>
  /** A change is on its way to the API. */
  pending: boolean
  toggleLibrary: (followed: boolean) => void
  changeStatus: (status: ReadingStatus) => void
  toggleCategory: (categoryId: number, shelved: boolean) => void
  createCategory: (name: string, onCreated: () => void) => void
}

/** Where one novel stands in the reader's library and shelves, and the changes the shelving menu makes to it. */
export function useNovelShelving(novelId: number): NovelShelving {
  const entry = useQuery(libraryEntriesQuery).data?.find((candidate) => candidate.novel.id === novelId)
  const categories = useQuery(categoriesQuery).data ?? NO_CATEGORIES
  const inLibrary = entry !== undefined

  const add = useAddToLibrary()
  const remove = useRemoveFromLibrary()
  const statusChange = useChangeReadingStatus()

  const shelve = useShelveNovel()
  const unshelve = useUnshelveNovel()
  const create = useCreateCategoryWithNovel()

  return {
    inLibrary,
    status: entry?.status,
    categories,
    shelvedIn: categoryIdsHolding(categories, novelId),
    pending: [add, remove, statusChange, shelve, unshelve, create].some((mutation) => mutation.isPending),
    toggleLibrary: (followed) => {
      if (followed) add.mutate(novelId)
      else remove.mutate(novelId)
    },
    changeStatus: (status) => {
      statusChange.mutate({ novelId, status })
    },
    toggleCategory: (categoryId, shelved) => {
      if (shelved) shelve.mutate({ novelId, categoryId, inLibrary })
      else unshelve.mutate({ categoryId, novelId })
    },
    createCategory: (name, onCreated) => {
      create.mutate({ name, novelId, inLibrary }, { onSuccess: onCreated })
    },
  }
}
