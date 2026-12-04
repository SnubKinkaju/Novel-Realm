import { StarIcon } from '@hugeicons/core-free-icons'
import { useState } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

const STARS = [1, 2, 3, 4, 5] as const
const STAR_SIZE = 28

interface StarInputProps {
  value: number
  onChange: (value: number) => void
  disabled: boolean
}

function starLabel(star: number): string {
  return star > 1 ? `${String(star)} étoiles` : `${String(star)} étoile`
}

/**
 * The rating a reader picks, as five stars. Hovering or focusing a star previews it and a click picks it; a radio group,
 * so that the keyboard and screen readers handle it.
 */
export function StarInput({ value, onChange, disabled }: Readonly<StarInputProps>) {
  const [preview, setPreview] = useState<number | null>(null)
  const shown = preview ?? value

  return (
    <div
      role='radiogroup'
      aria-label='Votre note'
      tabIndex={-1}
      className='inline-flex items-center gap-1'
      onMouseLeave={() => {
        setPreview(null)
      }}
    >
      {STARS.map((star) => (
        <button
          key={star}
          type='button'
          role='radio'
          aria-checked={value === star}
          aria-label={starLabel(star)}
          disabled={disabled}
          onClick={() => {
            onChange(star)
          }}
          onMouseEnter={() => {
            setPreview(star)
          }}
          onFocus={() => {
            setPreview(star)
          }}
          onBlur={() => {
            setPreview(null)
          }}
          className={cn(
            'rounded-md p-0.5 transition-transform focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/60',
            disabled ? 'cursor-not-allowed opacity-60' : 'hover:scale-110',
          )}
        >
          <Icon
            icon={StarIcon}
            size={STAR_SIZE}
            className={cn('transition-colors', star <= shown ? 'fill-current text-gold' : 'text-muted-foreground/40')}
          />
        </button>
      ))}
    </div>
  )
}
