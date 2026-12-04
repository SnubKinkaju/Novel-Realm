import { describe, expect, it } from 'vitest'
import { visibleChapters } from '@/features/catalog/chapter-list/lib/chapter-filter.helpers'

const CHAPTERS = [
  { id: 30, novelId: 1, chapterNumber: 3, title: 'The Dragon' },
  { id: 10, novelId: 1, chapterNumber: 1, title: 'Prologue' },
  { id: 120, novelId: 1, chapterNumber: 12, title: 'Epilogue' },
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
})
