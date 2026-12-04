import type { Chapter } from '@/lib/novels/novel.types'

const PERCENT = 100

/** Where a reader resumes a novel, and how far they read it. */
export interface ResumePoint {
  /** The first unread chapter, or the first chapter when every one is read; none when the novel has no chapter. */
  chapter: Chapter | undefined
  allRead: boolean
  readCount: number
}

export function resumePointOf(chapters: readonly Chapter[], readIds: ReadonlySet<number>): ResumePoint {
  const firstUnread = chapters.find((chapter) => !readIds.has(chapter.id))

  return {
    chapter: firstUnread ?? chapters[0],
    allRead: chapters.length > 0 && firstUnread === undefined,
    readCount: chapters.filter((chapter) => readIds.has(chapter.id)).length,
  }
}

/** The share of the chapters read, as a whole percentage; 0 for a novel without chapters. */
export function readPercent(readCount: number, total: number): number {
  return total > 0 ? Math.round((readCount / total) * PERCENT) : 0
}
