import { ArrowLeft01Icon, ArrowRight01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import type { Genre } from '@/lib/novels/novel.types'
import { cn } from '@/lib/styling/class-names'
import { useScrollEdges } from '../hooks/use-scroll-edges'

interface GenreBarProps {
  genres: Genre[]
  /** The selected genre, or null for every genre. */
  activeId: number | null
  onSelect: (genreId: number | null) => void
}

type Direction = 'left' | 'right'

const NUDGE_PX = 320

const PILL_CLASS = 'shrink-0 rounded-full border px-3 py-1 text-sm font-medium transition-colors'
const ACTIVE_PILL_CLASS = cn(PILL_CLASS, 'border-primary bg-primary text-primary-foreground')
const IDLE_PILL_CLASS = cn(PILL_CLASS, 'border-border text-muted-foreground hover:bg-secondary hover:text-foreground')

function Arrow({ direction, onClick }: Readonly<{ direction: Direction; onClick: () => void }>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-hidden
      tabIndex={-1}
      className={cn(
        'absolute top-1/2 z-10 grid size-7 -translate-y-1/2 place-items-center rounded-full',
        'bg-popover text-foreground shadow-lg ring-1 ring-foreground/10 transition hover:bg-accent',
        direction === 'left' ? 'left-0' : 'right-0',
      )}
    >
      <Icon icon={direction === 'left' ? ArrowLeft01Icon : ArrowRight01Icon} size={15} strokeWidth={2.4} />
    </button>
  )
}

/**
 * The genre filter on a single scrolling row. Native scrolling keeps every pill reachable by keyboard; the arrows are a
 * comfort for the mouse only, hidden from assistive technology.
 */
export function GenreBar({ genres, activeId, onSelect }: Readonly<GenreBarProps>) {
  const { scroller, scrollerRef, canPrevious, canNext } = useScrollEdges()

  const nudge = (direction: Direction) => {
    scroller?.scrollBy({ left: direction === 'left' ? -NUDGE_PX : NUDGE_PX, behavior: 'smooth' })
  }

  return (
    <div className='relative'>
      <div ref={scrollerRef} className='no-scrollbar flex gap-2 overflow-x-auto scroll-smooth'>
        <button
          type='button'
          className={activeId === null ? ACTIVE_PILL_CLASS : IDLE_PILL_CLASS}
          onClick={() => {
            onSelect(null)
          }}
        >
          Tous
        </button>
        {genres.map((genre) => (
          <button
            key={genre.id}
            type='button'
            className={activeId === genre.id ? ACTIVE_PILL_CLASS : IDLE_PILL_CLASS}
            onClick={() => {
              onSelect(genre.id)
            }}
          >
            {genre.name}
          </button>
        ))}
      </div>

      {canPrevious && (
        <Arrow
          direction='left'
          onClick={() => {
            nudge('left')
          }}
        />
      )}
      {canNext && (
        <Arrow
          direction='right'
          onClick={() => {
            nudge('right')
          }}
        />
      )}
    </div>
  )
}
