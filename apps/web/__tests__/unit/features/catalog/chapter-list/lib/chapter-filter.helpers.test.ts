import { describe, expect, it } from 'vitest'
import { filterByMarks, isMarkFiltered, startedPercent, visibleChapters } from '@/features/catalog/chapter-list/lib/chapter-filter.helpers'

const CHAPTERS = [
  { id: 30, novelId: 1, chapterNumber: 3, title: 'The Dragon', createdAt: '2026-01-03T00:00:00Z' },
  { id: 10, novelId: 1, chapterNumber: 1, title: 'Prologue', createdAt: '2026-01-01T00:00:00Z' },
  { id: 120, novelId: 1, chapterNumber: 12, title: 'Epilogue', createdAt: '2026-01-12T00:00:00Z' },
]

const idsOf = (chapters: { id: number }[]) => chapters.map((chapter) => chapter.id)

describe('visibleChapters', () => {
  it('sorts every chapter by number, both ways, without changing the list it reads', () => {
    expect(idsOf(visibleChapters(CHAPTERS, '', 'asc'))).toEqual([10, 30, 120])
    expect(idsOf(visibleChapters(CHAPTERS, '', 'desc'))).toEqual([120, 30, 10])
    expect(idsOf(CHAPTERS)).toEqual([30, 10, 120])
  })

  it('finds a chapter by its title, case aside, or by its number', () => {
    expect(idsOf(visibleChapters(CHAPTERS, ' dragon ', 'asc'))).toEqual([30])
    expect(idsOf(visibleChapters(CHAPTERS, '1', 'asc'))).toEqual([10, 120])
  })

  it('orders each catalog addition within the second and breaks equal titles by chapter number', () => {
    const chapters = CHAPTERS.map((chapter, index) => ({
      ...chapter,
      title: 'Volume',
      createdAt: index === 0 ? '2026-01-01T00:00:00.000100Z' : '2026-01-01T00:00:00Z',
    }))

    expect(idsOf(visibleChapters(chapters, '', 'asc', 'ADDED_AT'))).toEqual([10, 120, 30])
    expect(idsOf(visibleChapters(chapters, '', 'desc', 'TITLE'))).toEqual([120, 30, 10])
  })
})

describe('filterByMarks', () => {
  const marks = {
    progressById: new Map([
      [10, { read: true, scrollPosition: 100 }],
      [30, { read: false, scrollPosition: 42 }],
    ]),
    favoriteIds: new Set([120]),
  }

  it('keeps the chapters of each read state, in the order given', () => {
    expect(idsOf(filterByMarks(CHAPTERS, { read: 'all', favoritesOnly: false }, marks))).toEqual([30, 10, 120])
    expect(idsOf(filterByMarks(CHAPTERS, { read: 'unread', favoritesOnly: false }, marks))).toEqual([30, 120])
    expect(idsOf(filterByMarks(CHAPTERS, { read: 'started', favoritesOnly: false }, marks))).toEqual([30])
    expect(idsOf(filterByMarks(CHAPTERS, { read: 'read', favoritesOnly: false }, marks))).toEqual([10])
  })

  it('combines the favourites with the read state', () => {
    expect(idsOf(filterByMarks(CHAPTERS, { read: 'unread', favoritesOnly: true }, marks))).toEqual([120])
    expect(isMarkFiltered({ read: 'all', favoritesOnly: true })).toBe(true)
    expect(isMarkFiltered({ read: 'all', favoritesOnly: false })).toBe(false)
  })
})

describe('startedPercent', () => {
  it('shows a chapter begun and left before its end, not one read, untouched or finished', () => {
    expect(startedPercent({ read: false, scrollPosition: 42 })).toBe(42)
    expect(startedPercent({ read: true, scrollPosition: 42 })).toBeNull()
    expect(startedPercent({ read: false, scrollPosition: 0 })).toBeNull()
    expect(startedPercent({ read: false, scrollPosition: 100 })).toBeNull()
    expect(startedPercent(undefined)).toBeNull()
  })
})
