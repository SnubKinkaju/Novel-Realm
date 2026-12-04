import type { ChapterProgressResponse, NovelProgressSummaryResponse } from '@/lib/api/schema'

/** The progress of each chapter, by chapter id. */
export function toProgressById(progress: readonly ChapterProgressResponse[]): ReadonlyMap<number, ChapterProgressResponse> {
  return new Map(progress.map((chapter) => [chapter.chapterId, chapter]))
}

export function toReadIds(progress: readonly ChapterProgressResponse[]): ReadonlySet<number> {
  return new Set(progress.filter((chapter) => chapter.read).map((chapter) => chapter.chapterId))
}

/** The chapters left to read in each novel, never below zero. */
export function toRemainingByNovel(summaries: readonly NovelProgressSummaryResponse[]): ReadonlyMap<number, number> {
  return new Map(summaries.map((summary) => [summary.novelId, Math.max(0, summary.totalChapters - summary.readChapters)]))
}

/** The progress of a novel once the API answered a write with the new progress of some of its chapters. */
export function mergeProgress(
  progress: readonly ChapterProgressResponse[] | undefined,
  updated: readonly ChapterProgressResponse[],
): ChapterProgressResponse[] {
  const changedIds = new Set(updated.map((chapter) => chapter.chapterId))

  return [...(progress ?? []).filter((chapter) => !changedIds.has(chapter.chapterId)), ...updated]
}
