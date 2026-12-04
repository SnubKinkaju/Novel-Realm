import { useQuery } from '@tanstack/react-query'
import { useCallback, useMemo } from 'react'
import type { ChapterProgressResponse } from '@/lib/api/schema'
import { toProgressById, toReadIds } from '../lib/progress.mappers'
import { useMarkChapterRead, useMarkChaptersRead, useSaveChapterPosition } from './progress.mutations'
import { progressQueries } from './progress.queries'

const NO_PROGRESS: readonly ChapterProgressResponse[] = []

/**
 * The signed-in reader's progress on a novel, and the writes that change it. `loaded` turns true once the first read
 * answered, even with an error: the reader then restores no position.
 */
export function useNovelProgress(novelId: number) {
  const { data = NO_PROGRESS, isPending } = useQuery(progressQueries.ofNovel(novelId))
  const markRead = useMarkChapterRead(novelId).mutate
  const markBatch = useMarkChaptersRead(novelId).mutateAsync
  const savePosition = useSaveChapterPosition(novelId).mutate

  return {
    progressById: useMemo(() => toProgressById(data), [data]),
    readIds: useMemo(() => toReadIds(data), [data]),
    loaded: !isPending,
    setRead: useCallback(
      (chapterId: number, read: boolean) => {
        markRead({ chapterId, read })
      },
      [markRead],
    ),
    setReadBatch: useCallback(
      async (chapterIds: number[], read: boolean) => {
        if (chapterIds.length > 0) await markBatch({ chapterIds, read })
      },
      [markBatch],
    ),
    savePosition: useCallback(
      (chapterId: number, percent: number) => {
        savePosition({ chapterId, percent })
      },
      [savePosition],
    ),
  }
}
