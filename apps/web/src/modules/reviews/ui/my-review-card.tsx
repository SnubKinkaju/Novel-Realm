import { Delete02Icon, PencilEdit01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { StarRating } from '@/components/star-rating/ui/star-rating'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import type { ReviewResponse } from '@/lib/api/schema'
import { formatRelativeTime } from '@/lib/dates/relative-time'
import { useDeleteReview } from '../hooks/reviews.mutations'
import { ReviewBody } from './review-card'

interface MyReviewCardProps {
  novelId: number
  review: ReviewResponse
  pseudo: string
  avatarUrl: string | null
  onEdit: () => void
  onDeleted: () => void
}

export function MyReviewCard({ novelId, review, pseudo, avatarUrl, onEdit, onDeleted }: Readonly<MyReviewCardProps>) {
  const deletion = useDeleteReview(onDeleted)

  return (
    <article className='relative overflow-hidden rounded-2xl border border-primary/30 bg-primary/5 p-5'>
      <span aria-hidden className='absolute inset-y-0 left-0 w-0.5 bg-linear-to-b from-primary to-primary-active' />
      <div className='flex flex-wrap items-start justify-between gap-4'>
        <div className='flex min-w-0 items-center gap-3'>
          <UserAvatar pseudo={pseudo} avatarUrl={avatarUrl} className='size-11 shrink-0 ring-2 ring-primary/30' textClassName='text-sm' />
          <div className='min-w-0'>
            <p className='flex flex-wrap items-center gap-x-2 gap-y-1'>
              <span className='truncate font-heading text-sm font-bold uppercase tracking-wide'>{pseudo}</span>
              <span className='rounded-full bg-primary/15 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-primary'>
                Vous
              </span>
            </p>
            <p className='mt-1 flex items-center gap-2'>
              <StarRating value={review.rating} size={14} />
              <span className='text-xs text-muted-foreground'>{formatRelativeTime(review.createdAt)}</span>
            </p>
          </div>
        </div>

        <div className='flex shrink-0 gap-2'>
          <Button variant='ghost' size='sm' className='rounded-full' onClick={onEdit}>
            <Icon icon={PencilEdit01Icon} size={15} />
            Modifier
          </Button>
          <Button
            variant='destructive'
            size='sm'
            className='rounded-full'
            disabled={deletion.isPending}
            onClick={() => {
              deletion.mutate(novelId)
            }}
          >
            <Icon icon={Delete02Icon} size={15} />
            Supprimer
          </Button>
        </div>
      </div>

      <ReviewBody body={review.body} />
      {deletion.error !== null && <p className='mt-3 text-sm text-destructive'>{deletion.error.message}</p>}
    </article>
  )
}
