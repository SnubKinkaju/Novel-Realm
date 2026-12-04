import { Loading03Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import type { ReviewResponse } from '@/lib/api/schema'
import { ReviewCard } from './review-card'

interface OtherReviewsProps {
  reviews: ReviewResponse[]
  count: number
  hasMore: boolean
  loadingMore: boolean
  onLoadMore: () => void
}

export function OtherReviews({ reviews, count, hasMore, loadingMore, onLoadMore }: Readonly<OtherReviewsProps>) {
  return (
    <>
      <div className='flex items-baseline gap-2'>
        <h3 className='font-heading text-sm font-bold uppercase tracking-[0.14em] text-muted-foreground'>Les autres lecteurs</h3>
        <span className='text-xs tabular-nums text-muted-foreground/70'>{count}</span>
      </div>

      <ul className='space-y-3'>
        {reviews.map((review) => (
          <li key={review.id}>
            <ReviewCard review={review} />
          </li>
        ))}
      </ul>

      {hasMore && (
        <div className='flex justify-center'>
          <Button variant='outline' className='rounded-full' disabled={loadingMore} onClick={onLoadMore}>
            {loadingMore && <Icon icon={Loading03Icon} size={16} className='animate-spin' />}
            {loadingMore ? 'Chargement…' : "Voir plus d'avis"}
          </Button>
        </div>
      )}
    </>
  )
}
