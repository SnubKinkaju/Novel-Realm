import { ArrowLeft01Icon, ArrowRight01Icon, PlayIcon } from '@hugeicons/core-free-icons'
import Autoplay from 'embla-carousel-autoplay'
import useEmblaCarousel from 'embla-carousel-react'
import { useReducedMotion } from 'motion/react'
import { Icon } from '@/components/icon/ui/icon'
import type { Novel } from '@/lib/novels/novel.types'
import { cn } from '@/lib/styling/class-names'
import { AUTOPLAY_DELAY_MS, SLIDE_DURATION } from '../constants/featured.constants'
import { useCarouselState } from '../hooks/use-carousel-state'
import { HeroSlide } from './hero-slide'

const ROUND_CONTROL =
  'place-items-center rounded-full bg-background/60 text-foreground ring-1 ring-foreground/10 backdrop-blur transition hover:bg-background'

function PauseGlyph() {
  return (
    <svg viewBox='0 0 24 24' fill='currentColor' className='size-3' aria-hidden='true'>
      <rect x='6' y='5' width='4' height='14' rx='1' />
      <rect x='14' y='5' width='4' height='14' rx='1' />
    </svg>
  )
}

/** The featured novels as a looping banner that turns by itself, unless the reader asked for reduced motion. */
export function HeroCarousel({ novels }: Readonly<{ novels: Novel[] }>) {
  const reduceMotion = useReducedMotion() === true
  const [emblaRef, embla] = useEmblaCarousel(
    { loop: true, duration: SLIDE_DURATION },
    reduceMotion ? [] : [Autoplay({ delay: AUTOPLAY_DELAY_MS, stopOnInteraction: false, stopOnMouseEnter: true })],
  )
  const { selected, playing, toggleAutoplay } = useCarouselState(embla, !reduceMotion)

  if (novels.length === 0) return null

  return (
    <section className='relative' aria-roledescription='carrousel' aria-label='Romans à la une'>
      <div className='overflow-hidden rounded-2xl ring-1 ring-foreground/5' ref={emblaRef}>
        <div className='flex'>
          {novels.map((novel, position) => (
            <div
              key={novel.id}
              className='min-w-0 flex-[0_0_100%]'
              role='group'
              aria-roledescription='diapositive'
              aria-hidden={position !== selected}
              inert={position === selected ? undefined : true}
            >
              <HeroSlide novel={novel} />
            </div>
          ))}
        </div>
      </div>

      <button
        type='button'
        onClick={() => embla?.scrollPrev()}
        aria-label='Roman précédent'
        className={cn('absolute left-3 top-1/2 hidden size-10 -translate-y-1/2 sm:grid', ROUND_CONTROL)}
      >
        <Icon icon={ArrowLeft01Icon} size={20} strokeWidth={2.2} />
      </button>
      <button
        type='button'
        onClick={() => embla?.scrollNext()}
        aria-label='Roman suivant'
        className={cn('absolute right-3 top-1/2 hidden size-10 -translate-y-1/2 sm:grid', ROUND_CONTROL)}
      >
        <Icon icon={ArrowRight01Icon} size={20} strokeWidth={2.2} />
      </button>

      <div className='absolute bottom-4 left-6 flex items-center gap-3 sm:left-10'>
        <div className='flex gap-1.5'>
          {novels.map((novel, position) => (
            <button
              key={novel.id}
              type='button'
              onClick={() => embla?.scrollTo(position)}
              aria-label={`Aller au roman ${String(position + 1)}`}
              aria-current={position === selected}
              className={cn(
                'h-1.5 rounded-full transition-all',
                position === selected ? 'w-6 bg-primary' : 'w-1.5 bg-foreground/40 hover:bg-foreground/70',
              )}
            />
          ))}
        </div>
        {!reduceMotion && (
          <button
            type='button'
            onClick={toggleAutoplay}
            aria-label={playing ? 'Mettre en pause le défilement' : 'Reprendre le défilement'}
            className={cn('grid size-7', ROUND_CONTROL)}
          >
            {playing ? <PauseGlyph /> : <Icon icon={PlayIcon} size={13} strokeWidth={2.5} />}
          </button>
        )}
      </div>
    </section>
  )
}
