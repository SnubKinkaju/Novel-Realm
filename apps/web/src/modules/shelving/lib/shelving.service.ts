import { call } from '@/lib/api/api.call'
import type { FilingRequest, ReadingStatus } from '@/lib/api/schema'

export function addToLibrary(novelId: number, body: FilingRequest = {}) {
  return call('put', '/api/library/{novelId}', { path: { novelId }, body })
}

export function replaceShelves(novelId: number, body: FilingRequest) {
  return call('put', '/api/library/{novelId}/categories', { path: { novelId }, body })
}

export function changeReadingStatus(novelId: number, status: ReadingStatus) {
  return call('patch', '/api/library/{novelId}', { path: { novelId }, body: { status } })
}

export function removeFromLibrary(novelId: number) {
  return call('delete', '/api/library/{novelId}', { path: { novelId } })
}

export function createCategory(name: string, expectedShelfVersion: string) {
  return call('put', '/api/categories/by-name', { query: { name }, body: { expectedShelfVersion } })
}

export function renameCategory(categoryId: number, name: string) {
  return call('patch', '/api/categories/{id}', { path: { id: categoryId }, body: { name } })
}

export function deleteCategory(categoryId: number) {
  return call('delete', '/api/categories/{id}', { path: { id: categoryId } })
}
