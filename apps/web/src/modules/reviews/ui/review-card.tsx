import { StarIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { StarRating } from '@/components/star-rating/ui/star-rating'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import type { ReviewResponse } from '@/lib/api/schema'
import { formatRelativeTime } from '@/lib/dates/relative-time'
import { RATING_LABELS } from '../constants/reviews.constants'
import { wasEdited } from '../lib/reviews.helpers'

/** The comment of a review, kept as its author wrote it: line breaks included. A rating alone shows nothing. */
export function ReviewBody({ body }: Readonly<{ body: string | null }>) {
  if (body === null || body === '') return null

  return <p className='mt-4 whitespace-pre-line text-sm leading-relaxed text-foreground/85'>{body}</p>
}

export function ReviewCard({ review }: Readonly<{ review: ReviewResponse }>) {
  return (
    <article className='rounded-2xl border border-border bg-card p-5 transition-colors hover:bg-surface-2'>
      <div className='flex items-start justify-between gap-4'>
        <div className='flex min-w-0 items-center gap-3'>
          <UserAvatar
            pseudo={review.pseudo}
            avatarUrl={review.avatarUrl}
            className='size-11 shrink-0 ring-2 ring-border'
            textClassName='text-sm'
          />
          <div className='min-w-0'>
            <p className='truncate font-heading text-sm font-bold uppercase tracking-wide'>{review.pseudo}</p>
            <p className='mt-1 flex flex-wrap items-center gap-x-2 gap-y-1'>
              <StarRating value={review.rating} size={13} />
              <span className='text-xs text-muted-foreground'>
                {formatRelativeTime(review.createdAt)}
                {wasEdited(review) && ' · modifié'}
              </span>
            </p>
          </div>
        </div>

        <div className='shrink-0 text-right'>
          <span className='inline-flex items-center gap-1 rounded-full border border-gold/30 bg-gold/10 px-2.5 py-1 text-xs font-bold tabular-nums text-gold'>
            <Icon icon={StarIcon} size={12} className='fill-current' />
            {review.rating.toFixed(1)}
          </span>
          <p className='mt-1 text-[10px] font-bold uppercase tracking-wider text-muted-foreground/70'>{RATING_LABELS[review.rating]}</p>
        </div>
      </div>

      <ReviewBody body={review.body} />
    </article>
  )
}
