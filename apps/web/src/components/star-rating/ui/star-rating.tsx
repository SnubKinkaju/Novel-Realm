import { StarIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

const STARS = [1, 2, 3, 4, 5] as const
const DEFAULT_SIZE = 16
const PERCENT = 100

interface StarRatingProps {
  value: number
  size?: number
  className?: string
}

/** The share of one star a rating fills, from 0 to 1. */
function filledShare(value: number, star: number): number {
  return Math.max(0, Math.min(1, value - (star - 1)))
}

/**
 * A rating shown as five stars, read only. A fractional rating is drawn as it is: the last star is filled in part by a
 * clipped layer over it rather than rounded.
 */
export function StarRating({ value, size = DEFAULT_SIZE, className }: Readonly<StarRatingProps>) {
  return (
    <div className={cn('inline-flex items-center gap-0.5', className)} role='img' aria-label={`${value.toFixed(1)} sur 5`}>
      {STARS.map((star) => {
        const share = filledShare(value, star)

        return (
          <span key={star} className='relative inline-block shrink-0'>
            <Icon icon={StarIcon} size={size} className='text-muted-foreground/35' />
            {share > 0 && (
              <span className='absolute inset-y-0 left-0 overflow-hidden' style={{ width: `${String(share * PERCENT)}%` }} aria-hidden>
                <Icon icon={StarIcon} size={size} className='fill-current text-gold' />
              </span>
            )}
          </span>
        )
      })}
    </div>
  )
}
