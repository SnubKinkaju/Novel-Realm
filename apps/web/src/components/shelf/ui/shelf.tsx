import { ArrowLeft01Icon, ArrowRight01Icon } from '@hugeicons/core-free-icons'
import useEmblaCarousel, { type UseEmblaCarouselType } from 'embla-carousel-react'
import { useCallback, useRef, useSyncExternalStore, type ReactElement } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

interface ShelfProps {
  /** The cards to scroll through, one per slide, each with its own key. */
  items: ReactElement[]
  /** The width (flex-basis) of each card, responsive through Tailwind classes. */
  itemClassName?: string
  className?: string
}

type EmblaApi = UseEmblaCarouselType[1]

// About 2.3 cards in view on a phone, up to 6.5 on a very wide screen.
const DEFAULT_ITEM = 'flex-[0_0_44%] sm:flex-[0_0_30%] md:flex-[0_0_23%] lg:flex-[0_0_18.5%] xl:flex-[0_0_15.5%]'

interface ShelfState {
  canPrevious: boolean
  canNext: boolean
  /** The slides in view; null until Embla has measured them. */
  inView: number[] | null
}

const NOT_MEASURED: ShelfState = { canPrevious: false, canNext: false, inView: null }
const EMBLA_EVENTS = ['select', 'scroll', 'reInit', 'slidesInView'] as const

function sameState(left: ShelfState, right: ShelfState): boolean {
  return (
    left.canPrevious === right.canPrevious &&
    left.canNext === right.canNext &&
    left.inView?.length === right.inView?.length &&
    (left.inView ?? []).every((slide, position) => slide === right.inView?.[position])
  )
}

/**
 * Follows Embla's scroll position: which arrows apply, and which slides are in view. Embla is an external store, so it
 * is read through useSyncExternalStore; the last state is kept while nothing changed, as the store requires.
 */
function useShelfState(embla: EmblaApi): ShelfState {
  const last = useRef(NOT_MEASURED)

  const subscribe = useCallback(
    (notify: () => void) => {
      for (const event of EMBLA_EVENTS) embla?.on(event, notify)

      return () => {
        for (const event of EMBLA_EVENTS) embla?.off(event, notify)
      }
    },
    [embla],
  )

  const read = useCallback((): ShelfState => {
    if (embla === undefined) return NOT_MEASURED
    const next = { canPrevious: embla.canScrollPrev(), canNext: embla.canScrollNext(), inView: embla.slidesInView() }

    if (!sameState(last.current, next)) last.current = next

    return last.current
  }, [embla])

  return useSyncExternalStore(subscribe, read)
}

function EdgeFade({ side, visible }: Readonly<{ side: 'left' | 'right'; visible: boolean }>) {
  return (
    <div
      className={cn(
        'pointer-events-none absolute inset-y-0 w-12 from-background to-transparent transition-opacity',
        side === 'left' ? 'left-0 bg-linear-to-r' : 'right-0 bg-linear-to-l',
        visible ? 'opacity-100' : 'opacity-0',
      )}
    />
  )
}

function ShelfArrow({ direction, onClick }: Readonly<{ direction: 'left' | 'right'; onClick: () => void }>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-label={direction === 'left' ? 'Précédent' : 'Suivant'}
      className={cn(
        'absolute top-[34%] z-10 grid size-10 -translate-y-1/2 place-items-center rounded-full',
        'bg-background/80 text-foreground opacity-0 shadow-xl shadow-background/50 ring-1 ring-foreground/10 backdrop-blur',
        // Invisible at rest, so it takes no tap on a phone; hovering the shelf or focusing it brings it back.
        'pointer-events-none transition-all hover:scale-105 hover:bg-background focus-visible:opacity-100 group-hover/shelf:pointer-events-auto group-hover/shelf:opacity-100',
        direction === 'left' ? 'left-1' : 'right-1',
      )}
    >
      <Icon icon={direction === 'left' ? ArrowLeft01Icon : ArrowRight01Icon} size={20} strokeWidth={2.2} />
    </button>
  )
}

/** A horizontal shelf: free scrolling by drag and wheel, arrows on hover, and edge fades where more cards wait. */
export function Shelf({ items, itemClassName = DEFAULT_ITEM, className }: Readonly<ShelfProps>) {
  const [emblaRef, embla] = useEmblaCarousel({ align: 'start', dragFree: true, containScroll: 'trimSnaps' })
  const { canPrevious, canNext, inView } = useShelfState(embla)

  return (
    <div className={cn('group/shelf relative', className)}>
      <div className='overflow-hidden' ref={emblaRef}>
        <div className='flex gap-0.5 sm:gap-1'>
          {items.map((item, position) => {
            const hidden = inView !== null && !inView.includes(position)

            return (
              <div
                key={item.key}
                className={cn('min-w-0', itemClassName)}
                aria-hidden={hidden ? true : undefined}
                inert={hidden ? true : undefined}
              >
                {item}
              </div>
            )
          })}
        </div>
      </div>

      <EdgeFade side='left' visible={canPrevious} />
      <EdgeFade side='right' visible={canNext} />

      {canPrevious && <ShelfArrow direction='left' onClick={() => embla?.scrollPrev()} />}
      {canNext && <ShelfArrow direction='right' onClick={() => embla?.scrollNext()} />}
    </div>
  )
}
