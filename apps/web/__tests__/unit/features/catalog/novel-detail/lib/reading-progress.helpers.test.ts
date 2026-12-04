import { describe, expect, it } from 'vitest'
import { readPercent, resumePointOf } from '@/features/catalog/novel-detail/lib/reading-progress.helpers'

const CHAPTERS = [1, 2, 3].map((id) => ({ id, novelId: 7, chapterNumber: id, title: `Chapter ${String(id)}` }))

describe('resumePointOf', () => {
  it('resumes at the first unread chapter', () => {
    const resume = resumePointOf(CHAPTERS, new Set([1, 3]))

    expect(resume).toEqual({ chapter: CHAPTERS[1], allRead: false, readCount: 2 })
  })

  it('starts over at the first chapter once every chapter is read', () => {
    const resume = resumePointOf(CHAPTERS, new Set([1, 2, 3]))

    expect(resume).toEqual({ chapter: CHAPTERS[0], allRead: true, readCount: 3 })
  })

  it('has nowhere to resume in a novel without chapters', () => {
    expect(resumePointOf([], new Set())).toEqual({ chapter: undefined, allRead: false, readCount: 0 })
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
