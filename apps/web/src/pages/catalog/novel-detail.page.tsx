import { useQuery } from '@tanstack/react-query'
import { useParams } from 'react-router'
import { AsyncRegion } from '@/components/async-region/ui/async-region'
import { ChapterList } from '@/features/catalog/chapter-list'
import { NovelHero, NovelHeroSkeleton, NovelTabs, NovelUnavailable, resumePointOf, useNovelTab } from '@/features/catalog/novel-detail'
import { ApiError } from '@/lib/api/api.error'
import type { NovelDetail } from '@/lib/novels/novel.types'
import { novelChaptersQuery, novelQuery } from '@/lib/queries/novels.queries'
import { paths } from '@/lib/routing/paths.constants'
import { useChapterFavorites, useNovelProgress } from '@/modules/reading-progress'
import { ReviewSection } from '@/modules/reviews'

const NOT_FOUND = 404

function failureMessage(error: Error): string {
  return error instanceof ApiError && error.status === NOT_FOUND ? "Ce roman n'existe pas ou a été supprimé." : error.message
}

/** The loaded page of a novel: its head with the reader's progress, then its chapters or its reviews. */
function NovelPage({ novel, onReviewChanged }: Readonly<{ novel: NovelDetail; onReviewChanged: () => void }>) {
  const chapters = useQuery(novelChaptersQuery(novel.id))
  const { readIds, setRead, setReadBatch } = useNovelProgress(novel.id)
  const { favoriteIds, toggleFavorite } = useChapterFavorites(novel.id)
  const [tab, setTab] = useNovelTab()
  const resume = resumePointOf(chapters.data ?? [], readIds)

  return (
    <>
      <NovelHero
        novel={novel}
        chapterCount={chapters.data?.length}
        readCount={resume.readCount}
        resumeTo={resume.chapter === undefined ? null : paths.chapter(novel.id, resume.chapter.id)}
        resumeLabel={resume.allRead ? 'Relire depuis le début' : 'Continuer la lecture'}
      />

      <NovelTabs tab={tab} onChange={(next) => void setTab(next)} reviewCount={novel.ratingCount} />

      <div className='mx-auto max-w-5xl px-4 pb-16 pt-3 sm:px-6'>
        {tab === 'chapitres' ? (
          <ChapterList
            novelId={novel.id}
            chapters={chapters}
            readIds={readIds}
            favoriteIds={favoriteIds}
            onToggleRead={setRead}
            onToggleFavorite={toggleFavorite}
            onMarkBatch={setReadBatch}
          />
        ) : (
          <ReviewSection novelId={novel.id} onReviewChanged={onReviewChanged} />
        )}
      </div>
    </>
  )
}

/** The page of a novel, at `/novels/:id`. */
export function Component() {
  const { id } = useParams()
  const novelId = Number(id)
  const validId = Number.isInteger(novelId) && novelId > 0
  const novel = useQuery({ ...novelQuery(novelId), enabled: validId })

  if (!validId) return <NovelUnavailable message="Ce roman n'existe pas." />

  return (
    <AsyncRegion read={novel} pending={<NovelHeroSkeleton />} failed={(error) => <NovelUnavailable message={failureMessage(error)} />}>
      {(loaded) => (
        <NovelPage
          novel={loaded}
          // The server computes the average rating, never the client: a changed review reads the novel again. A failed
          // read keeps the average shown.
          onReviewChanged={() => void novel.refetch()}
        />
      )}
    </AsyncRegion>
  )
}
