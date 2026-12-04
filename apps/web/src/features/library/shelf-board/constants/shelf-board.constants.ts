import type { SelectOption } from '@/components/select-menu/ui/select-menu'
import type { SortOption } from '../types/shelf-board.types'

export const SORT_OPTIONS: SelectOption<SortOption>[] = [
  { value: 'recent', label: 'Récemment ajoutés' },
  { value: 'title', label: 'Titre (A→Z)' },
  { value: 'unread', label: "À lire d'abord" },
]

// The side rail takes about 230px on a desktop, which leaves room for 5 columns at most.
export const GRID_CLASS = 'grid grid-cols-2 gap-1 sm:grid-cols-3 md:grid-cols-4 xl:grid-cols-5'

export const SKELETON_COUNT = 10
