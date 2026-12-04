import { describe, expect, it } from 'vitest'
import { latestPerNovel } from '@/features/catalog/shelves/lib/continue-reading.helpers'

describe('latestPerNovel', () => {
  it('keeps the first entry of each novel, in the order of the history', () => {
    const history = [
      { novelId: 1, chapterId: 12 },
      { novelId: 2, chapterId: 20 },
      { novelId: 1, chapterId: 11 },
      { novelId: 3, chapterId: 30 },
    ]

    expect(latestPerNovel(history, 10).map((entry) => entry.chapterId)).toEqual([12, 20, 30])
  })

  it('stops at the limit', () => {
    const history = [{ novelId: 1 }, { novelId: 2 }, { novelId: 3 }]

    expect(latestPerNovel(history, 2)).toEqual([{ novelId: 1 }, { novelId: 2 }])
  })
})
