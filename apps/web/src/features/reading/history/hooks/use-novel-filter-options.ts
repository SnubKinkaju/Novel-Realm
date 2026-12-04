import { useMemo, useState } from 'react'
import type { SelectOption } from '@/components/select-menu/ui/select-menu'
import type { HistoryEntryResponse } from '@/lib/api/schema'
import { toNovelFilterOptions, withNovelTitles } from '../lib/novel-filter.helpers'

const NO_TITLES: ReadonlyMap<number, string> = new Map()

/**
 * The novels of the filter: those of every page read so far, so that the list stays whole while a filter narrows the
 * history to one novel.
 */
export function useNovelFilterOptions(entries: readonly HistoryEntryResponse[] | undefined): SelectOption<string>[] {
  const [titles, setTitles] = useState(NO_TITLES)
  const [counted, setCounted] = useState<readonly HistoryEntryResponse[] | undefined>(undefined)

  // Adjusted while rendering rather than in an effect: the page that brought new titles renders them at once.
  if (entries !== counted) {
    setCounted(entries)

    if (entries !== undefined) setTitles(withNovelTitles(titles, entries))
  }

  return useMemo(() => toNovelFilterOptions(titles), [titles])
}
