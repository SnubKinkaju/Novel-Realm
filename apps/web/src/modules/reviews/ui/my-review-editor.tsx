import { SentIcon } from '@hugeicons/core-free-icons'
import { useState, type SubmitEvent } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { StarInput } from '@/components/star-rating/ui/star-input'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import type { ReviewResponse } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { NO_RATING, RATING_LABELS, REVIEW_BODY_MAX } from '../constants/reviews.constants'
import { useSaveReview } from '../hooks/reviews.mutations'
import { bodyToSend, clampBody, isRated } from '../lib/reviews.helpers'

interface MyReviewEditorProps {
  novelId: number
  /** The published review being edited, or null for a first review. */
  review: ReviewResponse | null
  pseudo: string
  avatarUrl: string | null
  onSaved: () => void
  onCancel: () => void
}

interface ReviewBodyFieldProps {
  value: string
  onChange: (value: string) => void
}

function ReviewBodyField({ value, onChange }: Readonly<ReviewBodyFieldProps>) {
  return (
    <div className='relative mt-4'>
      <textarea
        value={value}
        onChange={(event) => {
          onChange(clampBody(event.target.value))
        }}
        rows={4}
        placeholder='Partagez votre ressenti sur ce roman (facultatif)…'
        aria-label='Votre commentaire'
        className='w-full resize-y rounded-xl border border-transparent bg-secondary px-4 py-3 pb-8 text-sm leading-relaxed text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-ring/60 focus:bg-input'
      />
      <span
        className={cn(
          'pointer-events-none absolute bottom-3 right-3 text-[11px] tabular-nums',
          value.length >= REVIEW_BODY_MAX ? 'text-destructive' : 'text-muted-foreground/60',
        )}
      >
        {value.length}/{REVIEW_BODY_MAX}
      </span>
    </div>
  )
}

/**
 * The form of the reader's review, for a first review or an edit of the published one. The draft starts from the
 * published review each time the form opens, and is dropped when it is cancelled.
 */
export function MyReviewEditor({ novelId, review, pseudo, avatarUrl, onSaved, onCancel }: Readonly<MyReviewEditorProps>) {
  const [rating, setRating] = useState(review?.rating ?? NO_RATING)
  const [body, setBody] = useState(review?.body ?? '')
  const save = useSaveReview(onSaved)
  const published = review !== null
  const idleLabel = published ? 'Enregistrer' : "Publier l'avis"

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()

    if (!isRated(rating) || save.isPending) return
    save.mutate({ novelId, rating, body: bodyToSend(body) })
  }

  function clear() {
    setRating(NO_RATING)
    setBody('')
  }

  return (
    <form onSubmit={submit} className='overflow-hidden rounded-2xl border border-border bg-card p-5 sm:p-6'>
      <div className='flex flex-col gap-5 sm:flex-row'>
        <div className='flex shrink-0 flex-row items-center gap-3 sm:w-24 sm:flex-col sm:gap-2'>
          <UserAvatar pseudo={pseudo} avatarUrl={avatarUrl} className='size-12 ring-2 ring-border sm:size-14' textClassName='text-base' />
          <p className='truncate font-heading text-xs font-bold uppercase tracking-wide sm:max-w-full sm:text-center'>{pseudo}</p>
        </div>

        <div className='min-w-0 flex-1'>
          <p className='text-[11px] font-bold uppercase tracking-[0.16em] text-muted-foreground'>
            {published ? 'Modifier votre note' : 'Votre note pour ce roman'}
          </p>

          <div className='mt-2 flex flex-wrap items-center gap-3'>
            <StarInput value={rating} onChange={setRating} disabled={save.isPending} />
            <span className={cn('text-sm font-semibold', isRated(rating) ? 'text-foreground' : 'text-muted-foreground')}>
              {isRated(rating) ? RATING_LABELS[rating] : 'Choisissez une note'}
            </span>
          </div>

          <ReviewBodyField value={body} onChange={setBody} />

          {save.error !== null && <p className='mt-3 text-sm text-destructive'>{save.error.message}</p>}

          <div className='mt-4 flex items-center justify-end gap-2 border-t border-border pt-4'>
            {published && (
              <Button type='button' variant='ghost' className='rounded-full' onClick={onCancel}>
                Annuler
              </Button>
            )}
            {!published && (isRated(rating) || body.length > 0) && (
              <Button type='button' variant='ghost' className='rounded-full' onClick={clear}>
                Tout effacer
              </Button>
            )}
            <Button type='submit' disabled={!isRated(rating) || save.isPending} className='rounded-full px-5 shadow-lg shadow-primary/25'>
              <Icon icon={SentIcon} size={15} />
              {save.isPending ? 'Envoi…' : idleLabel}
            </Button>
          </div>
        </div>
      </div>
    </form>
  )
}
