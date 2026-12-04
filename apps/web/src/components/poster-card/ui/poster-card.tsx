import { PlayIcon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import { NOVEL_STATUS_LABELS } from '@/lib/novels/novel-status.constants'
import type { Novel } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'

interface PosterCardProps {
  novel: Pick<Novel, 'id' | 'title' | 'author' | 'status' | 'coverImageUrl'>
  /** The chapters left to read, shown as a badge in the corner. */
  remaining?: number | undefined
}

function unreadTitle(remaining: number): string {
  const plural = remaining > 1 ? 's' : ''

  return `${String(remaining)} chapitre${plural} non lu${plural}`
}

/**
 * The poster of a novel: its cover zooms and a play button rises on hover, the title and author sit below. The whole
 * card links to the novel's page.
 */
export function PosterCard({ novel, remaining }: Readonly<PosterCardProps>) {
  return (
    <Link
      to={paths.novel(novel.id)}
      aria-label={`${novel.title}, par ${novel.author}`}
      className='group/card block rounded-lg p-1 transition-colors hover:bg-foreground/4 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/60'
    >
      <div className='relative mb-3 overflow-hidden rounded-lg shadow-lg shadow-background/40 ring-1 ring-foreground/5'>
        <NovelCover
          title={novel.title}
          coverImageUrl={novel.coverImageUrl}
          className='aspect-2/3 transition-transform duration-500 ease-out group-hover/card:scale-[1.05]'
        />

        <div className='pointer-events-none absolute inset-0 bg-linear-to-t from-background/60 via-transparent to-transparent opacity-0 transition-opacity duration-300 group-hover/card:opacity-100' />

        <span className='absolute left-2 top-2 rounded-full bg-background/55 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-foreground/90 backdrop-blur-sm'>
          {NOVEL_STATUS_LABELS[novel.status]}
        </span>

        {remaining !== undefined && remaining > 0 && (
          <span
            className='absolute bottom-2 left-2 grid min-w-5 place-items-center rounded-full bg-primary px-1.5 py-0.5 text-[10px] font-bold text-primary-foreground shadow'
            title={unreadTitle(remaining)}
          >
            {remaining}
          </span>
        )}

        {/* Decorative: the link already carries the card. */}
        <span className='absolute bottom-2 right-2 grid size-11 translate-y-3 place-items-center rounded-full bg-primary text-primary-foreground opacity-0 shadow-xl shadow-primary/40 transition-all duration-300 ease-out group-hover/card:translate-y-0 group-hover/card:opacity-100'>
          <Icon icon={PlayIcon} size={20} strokeWidth={2.5} />
        </span>
      </div>

      <h3 className='line-clamp-1 text-sm font-semibold text-foreground'>{novel.title}</h3>
      <p className='line-clamp-1 text-xs text-muted-foreground'>{novel.author}</p>
    </Link>
  )
}
