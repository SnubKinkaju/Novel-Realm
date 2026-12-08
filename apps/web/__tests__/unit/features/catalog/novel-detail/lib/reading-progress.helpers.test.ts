import { describe, expect, it } from 'vitest'
import { readPercent, resumePointOf } from '@/features/catalog/novel-detail/lib/reading-progress.helpers'

const TARGET = { chapterId: 8, chapterNumber: 8, scrollPosition: 42 }
const RESUME = { mode: 'RESUME', target: TARGET, lastFinished: null, totalChapters: 10, readChapters: 3 } as const

describe('resumePointOf', () => {
  it('links to the chapter chosen by the resolver', () => {
    expect(resumePointOf(7, RESUME).resumeTo).toBe('/novels/7/chapters/8')
    expect(resumePointOf(7, RESUME).resumeLabel).toBe('Reprendre ch. 8 · 42 %')
  })

  it('opens the actual finish and a reread at the top', () => {
    const point = resumePointOf(7, {
      ...RESUME,
      mode: 'REREAD',
      lastFinished: { chapterId: 2, chapterNumber: 2, finishedAt: '2026-01-01T10:00:00Z' },
    })

    expect(point.resumeTo).toBe('/novels/7/chapters/8?start=top')
    expect(point.finishedTo).toBe('/novels/7/chapters/2?start=top')
  })

  it('has nowhere to resume in a novel without chapters', () => {
    expect(resumePointOf(7, { ...RESUME, mode: 'EMPTY', target: null }).resumeTo).toBeNull()
  })
})

describe('readPercent', () => {
  it('rounds the share read to a whole percentage', () => {
    expect(readPercent(1, 3)).toBe(33)
    expect(readPercent(3, 3)).toBe(100)
  })

  it('is 0 for a novel without chapters', () => {
    expect(readPercent(0, 0)).toBe(0)
  })
})
