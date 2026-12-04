import { CheckmarkCircle02Icon, PlayIcon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'
import { readPercent } from '../lib/reading-progress.helpers'

interface NovelHeroProgressProps {
  /** Where the resume link leads. */
  resumeTo: string
  resumeLabel: string
  readCount: number
  /** The number of chapters, 0 until the table of contents is loaded. */
  total: number
}

/** The call to read, and beside it how far the reader got through the novel. */
export function NovelHeroProgress({ resumeTo, resumeLabel, readCount, total }: Readonly<NovelHeroProgressProps>) {
  const percent = readPercent(readCount, total)
  const finished = total > 0 && readCount >= total

  return (
    <div className='mt-7 flex flex-col items-center gap-5 sm:flex-row sm:items-center sm:gap-6'>
      <Link
        to={resumeTo}
        className='inline-flex shrink-0 items-center gap-2 rounded-full bg-primary px-6 py-3 text-sm font-bold text-primary-foreground shadow-xl shadow-primary/30 transition-all hover:bg-primary-active hover:shadow-primary/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-background'
      >
        <Icon icon={finished ? CheckmarkCircle02Icon : PlayIcon} size={17} strokeWidth={2.4} className={cn(!finished && 'fill-current')} />
        {resumeLabel}
      </Link>

      {total > 0 && (
        <div className='w-full min-w-0 max-w-xs'>
          <div className='flex items-baseline justify-between gap-3 text-xs'>
            <span className='font-medium text-muted-foreground'>
              {readCount} / {total} lus
            </span>
            <span className={cn('font-heading font-bold tabular-nums', finished ? 'text-up' : 'text-primary')}>{percent}%</span>
          </div>
          <div className='mt-1.5 h-1.5 overflow-hidden rounded-full bg-foreground/10'>
            <div
              className={cn(
                'h-full rounded-full transition-[width] duration-500 ease-out',
                finished ? 'bg-up' : 'bg-linear-to-r from-primary to-primary-active',
              )}
              style={{ width: `${String(percent)}%` }}
            />
          </div>
        </div>
      )}
    </div>
  )
}
