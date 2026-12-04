import type { SelectOption } from '@/components/select-menu/ui/select-menu'
import type { NovelStatus } from '@/lib/novels/novel.types'
import type { CatalogSort, StatusFilter } from '../types/explorer.types'

export const CATALOG_SORTS = ['recent', 'title', 'popularity'] as const satisfies readonly CatalogSort[]

export const NOVEL_STATUSES = ['ONGOING', 'COMPLETED'] as const satisfies readonly NovelStatus[]

/** The sort the API applies when none is asked, which the URL therefore leaves out. */
export const DEFAULT_SORT: CatalogSort = 'recent'

/** The novels of one page of the explorer's infinite scrolling. */
export const CATALOG_PAGE_SIZE = 24

/** The novels of a list that does not page, such as the home shelves and its explorer section. */
export const CATALOG_LIST_SIZE = 60

/** How long the search field waits after the last keystroke before it searches. */
export const SEARCH_DEBOUNCE_MS = 300

/** How far below the viewport the next page starts loading, so that scrolling rarely waits for it. */
export const LOAD_AHEAD_MARGIN = '800px'

export const STATUS_OPTIONS: SelectOption<StatusFilter>[] = [
  { value: '', label: 'Tous les statuts' },
  { value: 'ONGOING', label: 'En cours', dot: 'bg-primary' },
  { value: 'COMPLETED', label: 'Terminé', dot: 'bg-up' },
]

export const EXPLORER_SORT_OPTIONS: SelectOption<CatalogSort>[] = [
  { value: 'recent', label: 'Plus récents' },
  { value: 'popularity', label: 'Popularité' },
  { value: 'title', label: 'Alphabétique (A→Z)' },
]

export const HOME_SORT_OPTIONS: SelectOption<CatalogSort>[] = [
  { value: 'recent', label: 'Plus récents' },
  { value: 'title', label: 'Titre (A→Z)' },
  { value: 'popularity', label: 'Populaires' },
]

/** The explorer's grid: large posters, five columns at most, set close together. */
export const EXPLORER_GRID_CLASS = 'grid grid-cols-2 gap-1 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5'

export const HOME_GRID_CLASS = 'grid grid-cols-2 gap-1 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6'
