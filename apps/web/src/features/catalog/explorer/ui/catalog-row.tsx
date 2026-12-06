import { ArrowRight01Icon } from '@hugeicons/core-free-icons'
import { ShelvingMenu } from '@/modules/shelving'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import type { Novel } from '@/lib/novels/novel.types'
import { NOVEL_STATUS_LABELS } from '@/lib/novels/novel-status.constants'
import { paths } from '@/lib/routing/paths.constants'

/** A novel as one row of the explorer's list view. */
export function CatalogRow({ novel }: Readonly<{ novel: Novel }>) {
  const status = NOVEL_STATUS_LABELS[novel.status]

  return (
    <div className='flex items-center gap-2'>
      <Link
        to={paths.novel(novel.id)}
        aria-label={`${novel.title}, par ${novel.author} · ${status}`}
        className='group flex flex-1 items-center gap-4 rounded-xl bg-card p-3 ring-1 ring-foreground/5 transition-colors hover:bg-surface-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/60'
      >
        <div className='w-11 shrink-0 overflow-hidden rounded-md shadow-md shadow-background/40'>
          <NovelCover title={novel.title} coverImageUrl={novel.coverImageUrl} className='aspect-3/4' />
        </div>
        <div className='min-w-0 flex-1'>
          <p className='line-clamp-1 font-semibold text-foreground'>{novel.title}</p>
          <p className='line-clamp-1 text-xs text-muted-foreground'>{novel.author}</p>
        </div>
        <span className='hidden rounded-full bg-secondary px-2.5 py-1 text-xs font-medium text-muted-foreground sm:inline'>{status}</span>
        <Icon icon={ArrowRight01Icon} size={18} className='text-muted-foreground transition-transform group-hover:translate-x-0.5' />
      </Link>
      <ShelvingMenu novelId={novel.id} />
    </div>
  )
}
