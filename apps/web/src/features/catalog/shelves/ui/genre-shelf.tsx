import { ArrowRight01Icon, Compass01Icon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { Reveal } from '@/components/reveal/ui/reveal'
import { SectionHeader } from '@/components/section-header/ui/section-header'
import { Shelf } from '@/components/shelf/ui/shelf'
import type { Genre } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'
import { GENRE_ITEM_CLASS } from '../constants/shelves.constants'

interface GenreShelfProps {
  genres: Genre[]
  /** Filters the home's explorer section on a genre. */
  onPick: (genreId: number) => void
}

const TILE_CLASS =
  'group relative flex aspect-16/10 w-full flex-col overflow-hidden rounded-xl transition-colors hover:bg-surface-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/60'

function GenreTile({ genre, onPick }: Readonly<{ genre: Genre; onPick: (genreId: number) => void }>) {
  return (
    <button
      type='button'
      onClick={() => {
        onPick(genre.id)
      }}
      className={`${TILE_CLASS} border border-border/70 bg-card p-3.5 text-left hover:border-primary/40`}
    >
      {/* A glow of the accent on hover: one accent, a sober palette. */}
      <span className='pointer-events-none absolute -right-6 -top-8 size-24 rounded-full bg-primary/20 opacity-0 blur-2xl transition-opacity duration-300 group-hover:opacity-100' />
      <span className='relative font-heading text-sm font-bold leading-tight text-foreground sm:text-base'>{genre.name}</span>
      <span className='absolute -bottom-3 -right-2 text-primary/20 transition-colors group-hover:text-primary/40'>
        <Icon icon={Compass01Icon} size={64} strokeWidth={1.5} />
      </span>
    </button>
  )
}

/** The last tile of the row: it leads to the explorer page, where every genre is a filter. */
function GenreSeeMore() {
  return (
    <Link
      to={paths.explorer}
      aria-label='Voir tous les genres sur la page Explorer'
      className={`${TILE_CLASS} items-center justify-center gap-2 border border-dashed border-border bg-card/40 text-center hover:border-primary/50`}
    >
      <span className='grid size-9 place-items-center rounded-full bg-primary/12 text-primary transition-transform group-hover:scale-110'>
        <Icon icon={ArrowRight01Icon} size={18} strokeWidth={2.4} />
      </span>
      <span className='text-xs font-semibold text-muted-foreground group-hover:text-foreground'>Voir plus</span>
    </Link>
  )
}

/** The genres of the catalogue on a single row, each tile filtering the explorer section below. */
export function GenreShelf({ genres, onPick }: Readonly<GenreShelfProps>) {
  if (genres.length === 0) return null

  return (
    <Reveal>
      <section>
        <SectionHeader title='Parcourir par genre' icon={Compass01Icon} />
        <Shelf
          itemClassName={GENRE_ITEM_CLASS}
          items={[...genres.map((genre) => <GenreTile key={genre.id} genre={genre} onPick={onPick} />), <GenreSeeMore key='see-more' />]}
        />
      </section>
    </Reveal>
  )
}
