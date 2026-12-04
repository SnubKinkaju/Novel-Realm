import { describe, expect, it } from 'vitest'
import type { ChapterProgressResponse } from '@/lib/api/schema'
import { mergeProgress, toProgressById, toReadIds, toRemainingByNovel } from '@/modules/reading-progress/progress/lib/progress.mappers'

const progress = (chapterId: number, read: boolean, scrollPosition = 0): ChapterProgressResponse => ({
  chapterId,
  read,
  scrollPosition,
  readAt: '2026-11-01T10:00:00Z',
})

describe('progress mappers', () => {
  it('indexes the progress by chapter and lists the chapters read', () => {
    const list = [progress(1, true), progress(2, false, 40)]

    expect(toProgressById(list).get(2)?.scrollPosition).toBe(40)
    expect([...toReadIds(list)]).toEqual([1])
  })

  it('counts the chapters left in each novel, never below zero', () => {
    const remaining = toRemainingByNovel([
      { novelId: 7, totalChapters: 10, readChapters: 4 },
      { novelId: 8, totalChapters: 3, readChapters: 5 },
    ])

    expect(remaining.get(7)).toBe(6)
    expect(remaining.get(8)).toBe(0)
  })

  it('replaces the chapters a write changed and keeps the others', () => {
    const merged = mergeProgress([progress(1, false), progress(2, false)], [progress(2, true), progress(3, true)])

    expect(merged).toEqual([progress(1, false), progress(2, true), progress(3, true)])
    expect(mergeProgress(undefined, [progress(4, true)])).toEqual([progress(4, true)])
  })
})
