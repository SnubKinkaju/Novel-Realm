import { describe, expect, it } from 'vitest'
import { toNovelFilterOptions, withNovelTitles } from '@/features/reading/history/lib/novel-filter.helpers'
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

describe('novel filter helpers', () => {
  it('adds the novels of a page to those already known', () => {
    const titles = withNovelTitles(new Map([[1, 'Zénith']]), [entry(2, 'Aube'), entry(1, 'Zénith')])

    expect([...titles.entries()]).toEqual([
      [1, 'Zénith'],
      [2, 'Aube'],
    ])
  })

  it('lists every novel first, then the novels by title', () => {
    const options = toNovelFilterOptions(
      new Map([
        [1, 'Zénith'],
        [2, 'Éclat'],
        [3, 'Aube'],
      ]),
    )

    expect(options.map((option) => option.label)).toEqual(['Tous les romans', 'Aube', 'Éclat', 'Zénith'])
    expect(options[0]?.value).toBe('')
    expect(options[1]?.value).toBe('3')
  })
})
