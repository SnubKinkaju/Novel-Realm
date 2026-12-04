import { MessageMultiple01Icon, StarIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { StarRating } from '@/components/star-rating/ui/star-rating'
import type { ReviewSummaryResponse } from '@/lib/api/schema'
import { useSession } from '@/modules/session'
import { RATING_LABELS } from '../constants/reviews.constants'
import { useNovelReviews } from '../hooks/use-novel-reviews'
import { ratingBars } from '../lib/reviews.helpers'
import { MyReview } from './my-review'
import { OtherReviews } from './other-reviews'

const SKELETON_CARDS = ['first', 'second'] as const

interface ReviewSectionProps {
  novelId: number
  /** Told after the reader's review changed, so that the page reads the novel's average again. */
  onReviewChanged: () => void
}

interface EmptyReviewsProps {
  /** The reader reviewed the novel, so the invitation to be the first would be wrong. */
  hasMine: boolean
}

function EmptyReviews({ hasMine }: Readonly<EmptyReviewsProps>) {
  return (
    <div className='rounded-2xl border border-border/70 bg-card/50 px-6 py-12 text-center'>
      <span className='mx-auto grid size-12 place-items-center rounded-full bg-secondary text-muted-foreground'>
        <Icon icon={MessageMultiple01Icon} size={22} />
      </span>
      <p className='mt-4 text-sm text-muted-foreground'>
        {hasMine ? "Personne d'autre n'a encore donné son avis." : 'Aucun avis pour le moment — soyez le premier à noter ce roman.'}
      </p>
    </div>
  )
}

function RatingPanel({ summary }: Readonly<{ summary: ReviewSummaryResponse }>) {
  return (
    <section className='overflow-hidden rounded-2xl border border-border bg-card'>
      <div className='flex flex-col gap-6 p-5 sm:flex-row sm:items-center sm:gap-8 sm:p-6'>
        <div className='shrink-0 text-center sm:text-left'>
          <p className='font-heading text-6xl font-extrabold leading-none tabular-nums'>
            {summary.average.toFixed(1)}
            <span className='text-2xl font-bold text-muted-foreground/60'>/5</span>
          </p>
          <div className='mt-2.5 flex justify-center sm:justify-start'>
            <StarRating value={summary.average} size={17} />
          </div>
          <p className='mt-2 text-xs text-muted-foreground'>
            {summary.count} avis · {RATING_LABELS[Math.round(summary.average)] ?? '—'}
          </p>
        </div>

        <div className='min-w-0 flex-1 space-y-1.5'>
          {ratingBars(summary).map(({ star, count, share }) => (
            <div key={star} className='flex items-center gap-3'>
              <span className='flex w-8 shrink-0 items-center gap-0.5 text-xs font-medium tabular-nums text-muted-foreground'>
                {star}
                <Icon icon={StarIcon} size={11} className='fill-current text-gold/70' />
              </span>
              <div className='h-2 min-w-0 flex-1 overflow-hidden rounded-full bg-secondary'>
                <div
                  className='h-full rounded-full bg-linear-to-r from-gold/70 to-gold transition-[width] duration-500 ease-out'
                  style={{ width: `${String(share)}%` }}
                />
              </div>
              <span className='w-6 shrink-0 text-right text-xs tabular-nums text-muted-foreground/70'>{count}</span>
            </div>
          ))}
        </div>
      </div>
    </section>
  )
}

function ReviewsSkeleton() {
  return (
    <div className='space-y-3'>
      {SKELETON_CARDS.map((card) => (
        <div key={card} className='h-28 animate-pulse rounded-2xl bg-secondary' />
      ))}
    </div>
  )
}

export function ReviewSection({ novelId, onReviewChanged }: Readonly<ReviewSectionProps>) {
  const user = useSession()
  const reviews = useNovelReviews(novelId, user?.id)
  const { summary, myReview, others } = reviews

  if (reviews.error !== null) {
    return (
      <p className='rounded-xl border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive'>
        Impossible de charger les avis : {reviews.error.message}
      </p>
    )
  }

  return (
    <div className='space-y-6'>
      {summary !== undefined && summary.count > 0 && <RatingPanel summary={summary} />}

      <MyReview
        key={myReview?.id ?? 'new'}
        novelId={novelId}
        review={myReview}
        pseudo={user?.pseudo ?? ''}
        avatarUrl={user?.avatarUrl ?? null}
        onChanged={onReviewChanged}
      />

      {others === undefined && <ReviewsSkeleton />}
      {others?.length === 0 && <EmptyReviews hasMine={myReview !== null} />}
      {others !== undefined && others.length > 0 && (
        <OtherReviews
          reviews={others}
          count={reviews.othersCount}
          hasMore={reviews.hasMore}
          loadingMore={reviews.loadingMore}
          onLoadMore={reviews.loadMore}
        />
      )}
    </div>
  )
}
