import { BookOpen01Icon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { StarRating } from '@/components/star-rating/ui/star-rating'
import { NOVEL_STATUS_LABELS } from '@/lib/novels/novel-status.constants'
import type { Genre, NovelDetail } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'

interface NovelHeroMetaProps {
  novel: NovelDetail
  /** The number of chapters, once the table of contents is loaded. */
  chapterCount: number | undefined
}

/** The line above the title: the publication status, the number of chapters and the average rating. */
export function NovelHeroMeta({ novel, chapterCount }: Readonly<NovelHeroMetaProps>) {
  return (
    <div className='flex flex-wrap items-center justify-center gap-x-3 gap-y-2 sm:justify-start'>
      <span className='inline-flex items-center gap-1.5 rounded-full border border-foreground/15 bg-foreground/8 px-3 py-1 text-[11px] font-semibold uppercase tracking-[0.14em] text-foreground backdrop-blur-sm'>
        <span className={cn('size-1.5 rounded-full', novel.status === 'COMPLETED' ? 'bg-up' : 'bg-primary')} />
        {NOVEL_STATUS_LABELS[novel.status]}
      </span>
      {chapterCount !== undefined && (
        <span className='inline-flex items-center gap-1.5 text-xs font-medium text-muted-foreground'>
          <Icon icon={BookOpen01Icon} size={14} />
          {chapterCount} chapitre{chapterCount > 1 ? 's' : ''}
        </span>
      )}
      {novel.ratingCount > 0 && (
        <span className='inline-flex items-center gap-1.5 text-xs font-medium text-muted-foreground'>
          <StarRating value={novel.averageRating} size={13} />
          <span className='font-semibold text-foreground'>{novel.averageRating.toFixed(1)}</span>({novel.ratingCount})
        </span>
      )}
    </div>
  )
}

/** The genres of a novel, each opening the explorer filtered on it. */
export function GenreLinks({ genres }: Readonly<{ genres: Genre[] }>) {
  if (genres.length === 0) return null

  return (
    <div className='mt-4 flex flex-wrap justify-center gap-1.5 sm:justify-start'>
      {genres.map((genre) => (
        <Link
          key={genre.id}
          to={`${paths.explorer}?genreId=${String(genre.id)}`}
          className='rounded-full border border-foreground/12 bg-foreground/5 px-3 py-1 text-xs font-medium text-muted-foreground backdrop-blur-sm transition-colors hover:border-primary/50 hover:bg-primary/12 hover:text-foreground'
        >
          {genre.name}
        </Link>
      ))}
    </div>
  )
}
