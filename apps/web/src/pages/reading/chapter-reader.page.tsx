import { useParams } from 'react-router'
import { ChapterReader } from '@/features/reading/reader'

/** The reader, at /novels/:novelId/chapters/:chapterId, outside the site's shell. */
export function Component() {
  const { novelId, chapterId } = useParams()

  return <ChapterReader novelId={Number(novelId)} chapterId={Number(chapterId)} />
}
