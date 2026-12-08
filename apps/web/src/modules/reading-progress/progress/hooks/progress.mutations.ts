import { useMutation, useQueryClient } from '@tanstack/react-query'
import { under } from '@/lib/api/api.query'
import { call } from '@/lib/api/api.call'
import type { ChapterProgressResponse } from '@/lib/api/schema'
import { mergeProgress } from '../lib/progress.mappers'
import { progressQueries } from './progress.queries'

interface ChapterReadChange {
  chapterId: number
  read: boolean
}

interface ChaptersReadChange {
  chapterIds: number[]
  read: boolean
}

interface ChapterPosition {
  chapterId: number
  /** From 0 to 100; 100 marks the chapter read. */
  percent: number
}

// The API answers each write with the new progress of the chapters it changed: the novel's progress takes it in place
// of a second read, as the reader saves its position every few seconds while scrolling.
function useMergeIntoNovelProgress(novelId: number): (updated: ChapterProgressResponse[]) => void {
  const client = useQueryClient()

  return (updated) => {
    client.setQueryData(progressQueries.ofNovel(novelId).queryKey, (progress) => mergeProgress(progress, updated))
  }
}

export function useMarkChapterRead(novelId: number) {
  const merge = useMergeIntoNovelProgress(novelId)
  const client = useQueryClient()

  return useMutation({
    mutationFn: ({ chapterId, read }: ChapterReadChange) =>
      call('put', '/api/progress/chapters/{chapterId}', { path: { chapterId }, body: { read } }),
    onSuccess: (progress) => {
      merge([progress])
      void client.invalidateQueries(under('/api/progress/novels/{novelId}/resume', '/api/progress/summary'))
    },
  })
}

export function useMarkChaptersRead(novelId: number) {
  const merge = useMergeIntoNovelProgress(novelId)

  return useMutation({
    mutationFn: (change: ChaptersReadChange) => call('put', '/api/progress/chapters/batch', { body: change }),
    onSuccess: merge,
  })
}

export function useSaveChapterPosition(novelId: number) {
  const merge = useMergeIntoNovelProgress(novelId)

  return useMutation({
    scope: { id: `reader-${String(novelId)}` },
    mutationFn: ({ chapterId, percent }: ChapterPosition) =>
      call('put', '/api/progress/chapters/{chapterId}/position', { path: { chapterId }, body: { percent } }),
    onSuccess: (progress) => {
      merge([progress])
    },
  })
}
