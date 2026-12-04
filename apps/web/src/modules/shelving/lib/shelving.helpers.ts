import type { CategoryDetailResponse } from '@/lib/api/schema'

/** The ids of the shelves that already hold the novel. */
export function categoryIdsHolding(categories: readonly CategoryDetailResponse[], novelId: number): Set<number> {
  return new Set(categories.filter((category) => category.novels.some((novel) => novel.id === novelId)).map((category) => category.id))
}
