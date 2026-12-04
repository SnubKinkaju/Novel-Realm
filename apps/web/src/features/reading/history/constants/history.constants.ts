import type { SelectOption } from '@/components/select-menu/ui/select-menu'
import type { HistorySort } from '@/modules/reading-progress'

export const HISTORY_SORT_OPTIONS: SelectOption<HistorySort>[] = [
  { value: 'date', label: 'Plus récents' },
  { value: 'novel', label: 'Par roman' },
]

/** The value of the novel filter that shows every novel. */
export const ALL_NOVELS = ''
