import { Link } from 'react-router'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import { formatShortDate } from '@/lib/dates/calendar-dates'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'
import { READING_STATUS, ShelvingMenu } from '@/modules/shelving'
import type { ShelfItem } from '../types/shelf-board.types'

interface LibraryRowProps {
  item: ShelfItem
  /** The chapters left to read, when the reader has started the novel. */
  remaining: number | undefined
}

function rowLabel({ novel, status }: ShelfItem, remaining: number | undefined): string {
  return [
    `${novel.title}, par ${novel.author}`,
    status === undefined ? null : READING_STATUS[status].label,
    remaining !== undefined && remaining > 0 ? `${String(remaining)} à lire` : null,
  ]
    .filter((part) => part !== null)
    .join(' · ')
}

function ProgressBadge({ remaining }: Readonly<{ remaining: number | undefined }>) {
  if (remaining === undefined) return null

  if (remaining > 0) {
    return (
      <span className='pointer-events-none hidden rounded-full bg-primary/12 px-2.5 py-1 text-xs font-semibold text-primary md:inline'>
        {remaining} à lire
      </span>
    )
  }

  return (
    <span className='pointer-events-none hidden rounded-full bg-up/12 px-2.5 py-1 text-xs font-semibold text-up md:inline'>À jour</span>
  )
}

/**
 * A row of the list view: cover, title and author, status, progress, date added and the shelving menu. The link covers
 * the whole row; only the menu and its panel stay clickable above it.
 */
export function LibraryRow({ item, remaining }: Readonly<LibraryRowProps>) {
  const { novel, status, addedAt } = item

  return (
    <div className='group relative flex items-center gap-4 rounded-xl bg-card p-3 pr-4 ring-1 ring-foreground/5 transition-colors hover:bg-surface-2'>
      <Link
        to={paths.novel(novel.id)}
        aria-label={rowLabel(item, remaining)}
        className='absolute inset-0 rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/60'
      />

      <div className='pointer-events-none relative flex min-w-0 flex-1 items-center gap-4'>
        <div className='w-11 shrink-0 overflow-hidden rounded-md shadow-md shadow-background/40'>
          <NovelCover title={novel.title} coverImageUrl={novel.coverImageUrl} className='aspect-3/4' />
        </div>
        <div className='min-w-0 flex-1'>
          <p className='line-clamp-1 font-semibold text-foreground'>{novel.title}</p>
          <p className='line-clamp-1 text-xs text-muted-foreground'>{novel.author}</p>
        </div>
      </div>

      <div className='relative z-10 flex shrink-0 items-center gap-2'>
        {addedAt !== undefined && (
          <span className='pointer-events-none hidden text-xs text-muted-foreground/70 xl:block'>Ajouté le {formatShortDate(addedAt)}</span>
        )}
        {status !== undefined && (
          <span className='pointer-events-none hidden items-center gap-1.5 rounded-full bg-secondary px-2.5 py-1 text-xs font-medium text-muted-foreground sm:inline-flex'>
            <span className={cn('size-2 rounded-full', READING_STATUS[status].dot)} />
            {READING_STATUS[status].label}
          </span>
        )}
        <ProgressBadge remaining={remaining} />
        <div className='pointer-events-auto'>
          <ShelvingMenu novelId={novel.id} />
        </div>
      </div>
    </div>
  )
}
