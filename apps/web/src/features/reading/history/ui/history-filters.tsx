import { ArrowUpDownIcon, Book02Icon } from '@hugeicons/core-free-icons'
import { SelectMenu, type SelectOption } from '@/components/select-menu/ui/select-menu'
import type { HistorySort } from '@/modules/reading-progress'
import { ALL_NOVELS, HISTORY_SORT_OPTIONS } from '../constants/history.constants'

interface HistoryFiltersProps {
  sort: HistorySort
  onSortChange: (sort: HistorySort) => void
  novelId: number | null
  novelOptions: SelectOption<string>[]
  onNovelChange: (novelId: number | null) => void
}

export function HistoryFilters({ sort, onSortChange, novelId, novelOptions, onNovelChange }: Readonly<HistoryFiltersProps>) {
  return (
    <div className='mb-6 flex flex-wrap items-center gap-2'>
      <SelectMenu
        value={sort}
        options={HISTORY_SORT_OPTIONS}
        onChange={onSortChange}
        label="Trier l'historique"
        icon={ArrowUpDownIcon}
        align='start'
      />
      <SelectMenu
        value={novelId === null ? ALL_NOVELS : String(novelId)}
        options={novelOptions}
        onChange={(value) => {
          onNovelChange(value === ALL_NOVELS ? null : Number(value))
        }}
        label='Filtrer par roman'
        icon={Book02Icon}
        align='start'
      />
    </div>
  )
}
