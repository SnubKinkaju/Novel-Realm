import { useQuery } from '@tanstack/react-query'
import { novelChaptersQuery, novelQuery } from '@/lib/queries/novels.queries'
import { adjacentChapterIds, chapterFailure, isEntityId } from '../lib/reader-chapter.helpers'
import { chapterQuery } from './chapter.queries'

const toTitle = (novel: { title: string }) => novel.title

/**
 * The chapter the reader shows, with what surrounds it: the novel's title and the chapters before and after. `failure`
 * says why the chapter cannot be shown; the title and the neighbours simply stay unknown when their reads fail.
 */
export function useReaderChapter(novelId: number, chapterId: number) {
  const validNovel = isEntityId(novelId)
  const chapter = useQuery({ ...chapterQuery(chapterId), enabled: isEntityId(chapterId) })
  const novelTitle = useQuery({ ...novelQuery(novelId), enabled: validNovel, select: toTitle }).data ?? null
  const chapters = useQuery({ ...novelChaptersQuery(novelId), enabled: validNovel }).data

  return {
    chapter: chapter.data,
    failure: chapterFailure(chapterId, chapter.error),
    novelTitle,
    ...adjacentChapterIds(chapters, chapterId),
  }
}
