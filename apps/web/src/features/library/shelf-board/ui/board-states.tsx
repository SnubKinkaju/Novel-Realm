import { ArrowRight01Icon, Bookshelf01Icon, Folder01Icon, SearchRemoveIcon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { PosterSkeleton } from '@/components/poster-card/ui/poster-skeleton'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'
import { GRID_CLASS, SKELETON_COUNT } from '../constants/shelf-board.constants'

const SKELETON_KEYS = Array.from({ length: SKELETON_COUNT }, (_, index) => `skeleton-${String(index)}`)

interface BoardEmptyStateProps {
  /** The board shows the whole library rather than one shelf. */
  isAll: boolean
  filtered: boolean
  onReset: () => void
}

function NoMatch({ onReset }: Readonly<{ onReset: () => void }>) {
  return (
    <div className='rounded-2xl border border-border/70 bg-card/50 px-6 py-14 text-center'>
      <span className='mx-auto grid size-12 place-items-center rounded-full bg-secondary text-muted-foreground'>
        <Icon icon={SearchRemoveIcon} size={22} />
      </span>
      <p className='mt-4 text-sm text-muted-foreground'>Aucun roman ne correspond à ces filtres.</p>
      <button type='button' onClick={onReset} className='mt-3 text-sm font-semibold text-primary hover:underline'>
        Réinitialiser les filtres
      </button>
    </div>
  )
}

export function BoardSkeleton() {
  return (
    <div className={GRID_CLASS}>
      {SKELETON_KEYS.map((key) => (
        <PosterSkeleton key={key} />
      ))}
    </div>
  )
}

export function LoadError({ message, className }: Readonly<{ message: string; className?: string }>) {
  return (
    <p className={cn('rounded-xl border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive', className)}>
      {message}
    </p>
  )
}

export function BoardEmptyState({ isAll, filtered, onReset }: Readonly<BoardEmptyStateProps>) {
  if (filtered) return <NoMatch onReset={onReset} />

  return (
    <div className='rounded-2xl border border-border/70 bg-card/50 px-6 py-16 text-center'>
      <span className='mx-auto grid size-14 place-items-center rounded-2xl bg-primary/12 text-primary'>
        <Icon icon={isAll ? Bookshelf01Icon : Folder01Icon} size={26} />
      </span>
      <p className='mt-5 font-heading text-lg font-bold'>{isAll ? 'Votre bibliothèque est vide' : 'Cette étagère est vide'}</p>
      <p className='mx-auto mt-1.5 max-w-sm text-sm leading-relaxed text-muted-foreground'>
        {isAll
          ? 'Suivez des romans pour les retrouver ici et suivre votre progression.'
          : 'Rangez-y des romans via le cœur en coin de carte, section « Étagères ».'}
      </p>
      {isAll && (
        <Link
          to={paths.explorer}
          className='mt-5 inline-flex items-center gap-1.5 rounded-full bg-primary px-5 py-2.5 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/25 transition-colors hover:bg-primary-active'
        >
          Parcourir le catalogue
          <Icon icon={ArrowRight01Icon} size={15} strokeWidth={2.5} />
        </Link>
      )}
    </div>
  )
}
