import type { SelectOption } from '@/components/select-menu/ui/select-menu'
import type { HistoryEntryResponse } from '@/lib/api/schema'
import { ALL_NOVELS } from '../constants/history.constants'

/** The titles known so far, with those of a newly read page added. */
export function withNovelTitles(
  titles: ReadonlyMap<number, string>,
  entries: readonly HistoryEntryResponse[],
): ReadonlyMap<number, string> {
  const next = new Map(titles)

  for (const entry of entries) next.set(entry.novelId, entry.novelTitle)

  return next
}

/** The options of the novel filter: every novel first, then the novels by title in French order. */
export function toNovelFilterOptions(titles: ReadonlyMap<number, string>): SelectOption<string>[] {
  const novels = [...titles.entries()]
    .sort(([, first], [, second]) => first.localeCompare(second, 'fr'))
    .map(([novelId, title]) => ({ value: String(novelId), label: title }))

  return [{ value: ALL_NOVELS, label: 'Tous les romans' }, ...novels]
}
