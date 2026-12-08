import type { FilingRequest, LibraryItemResponse, ShelfSummaryResponse } from '@/lib/api/schema'

export interface FilingDraft {
  summary: ShelfSummaryResponse
  entry: LibraryItemResponse | undefined
  ids: number[]
  names: string[]
}

export function filingRequest(draft: FilingDraft | null): FilingRequest {
  if (draft === null) return {}

  return {
    placement: { categoryIds: draft.ids, newCategoryNames: draft.names },
    expectedShelfVersion: draft.summary.shelfVersion,
    expectedMembershipVersion: draft.entry?.membershipVersion ?? null,
  }
}

export function placementNotice(ids: readonly number[], summary?: ShelfSummaryResponse) {
  if (ids.length === 0) return 'Sans étagère'
  const names = summary?.categories.filter((shelf) => ids.includes(shelf.id)).map((shelf) => shelf.name)

  return names?.length === ids.length ? names.join(', ') : 'Roman rangé'
}

export function matchesPlacement(draft: FilingDraft | null, restored: FilingDraft) {
  if (restored.entry === undefined) return false

  if (draft?.entry === undefined) return true
  const byName = new Map(restored.summary.categories.map((shelf) => [shelf.name, shelf.id]))
  const expected = new Set([...draft.ids, ...draft.names.map((name) => byName.get(name))])

  return expected.size === restored.ids.length && restored.ids.every((id) => expected.has(id))
}
