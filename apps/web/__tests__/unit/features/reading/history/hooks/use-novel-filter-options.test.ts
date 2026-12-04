import { renderHook } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { useNovelFilterOptions } from '@/features/reading/history/hooks/use-novel-filter-options'
import type { HistoryEntryResponse } from '@/lib/api/schema'

const entry = (novelId: number, novelTitle: string): HistoryEntryResponse => ({
  chapterId: novelId * 10,
  chapterNumber: 1,
  chapterTitle: 'Le début',
  novelId,
  novelTitle,
  novelCoverImageUrl: null,
  read: false,
  scrollPosition: 0,
  readAt: '2026-11-01T10:00:00Z',
})

describe('useNovelFilterOptions', () => {
  it('keeps the novels of the pages already read while a filter narrows the list', () => {
    const { result, rerender } = renderHook(({ entries }) => useNovelFilterOptions(entries), {
      initialProps: { entries: [entry(1, 'Aube'), entry(2, 'Zénith')] as HistoryEntryResponse[] | undefined },
    })

    rerender({ entries: undefined })
    rerender({ entries: [entry(2, 'Zénith')] })

    expect(result.current.map((option) => option.label)).toEqual(['Tous les romans', 'Aube', 'Zénith'])
  })
})
