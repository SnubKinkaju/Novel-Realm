import { call } from '@/lib/api/api.call'
import type { CategoryDetailResponse, ReadingStatus } from '@/lib/api/schema'

/** A novel to put on a shelf, and whether the reader already follows it. */
export interface ShelfPlacement {
  novelId: number
  categoryId: number
  inLibrary: boolean
}

/** A shelf to create with a first novel on it. */
export interface NewShelf {
  name: string
  novelId: number
  inLibrary: boolean
}

export function addToLibrary(novelId: number) {
  return call('post', '/api/library', { body: { novelId } })
}

export function changeReadingStatus(novelId: number, status: ReadingStatus) {
  return call('patch', '/api/library/{novelId}', { path: { novelId }, body: { status } })
}

export function removeFromLibrary(novelId: number) {
  return call('delete', '/api/library/{novelId}', { path: { novelId } })
}

export function createCategory(name: string) {
  return call('post', '/api/categories', { body: { name } })
}

export function renameCategory(categoryId: number, name: string) {
  return call('patch', '/api/categories/{id}', { path: { id: categoryId }, body: { name } })
}

export function deleteCategory(categoryId: number) {
  return call('delete', '/api/categories/{id}', { path: { id: categoryId } })
}

export function removeNovelFromCategory(categoryId: number, novelId: number) {
  return call('delete', '/api/categories/{id}/novels/{novelId}', { path: { id: categoryId, novelId } })
}

/** A shelf holds followed novels only: shelving a novel the reader does not follow adds it to the library first. */
export async function shelveNovel({ novelId, categoryId, inLibrary }: ShelfPlacement): Promise<CategoryDetailResponse> {
  if (!inLibrary) await addToLibrary(novelId)

  return call('post', '/api/categories/{id}/novels', { path: { id: categoryId }, body: { novelId } })
}

export async function createCategoryWithNovel({ name, novelId, inLibrary }: NewShelf): Promise<CategoryDetailResponse> {
  const category = await createCategory(name)

  return shelveNovel({ novelId, categoryId: category.id, inLibrary })
}
