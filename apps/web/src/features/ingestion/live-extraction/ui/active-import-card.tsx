import type { ActiveImport } from '@/lib/api/schema'
import { formatElapsedTime } from '@/lib/dates/elapsed-time'
import { CLOCK_TICK_MS } from '../constants/live-extraction.constants'
import { useNow } from '../hooks/use-now'
import { formatCount, phaseLabel, progressPercent } from '../lib/ingestion-status.helpers'

function ProgressBar({ percent }: Readonly<{ percent: number | null }>) {
  if (percent === null) {
    return <div className='h-full w-1/3 animate-pulse rounded-full bg-primary/60' />
  }

  return (
    <div className='h-full rounded-full bg-primary transition-[width] duration-700 ease-out' style={{ width: `${String(percent)}%` }} />
  )
}

/** The running import: its title, its phase, a progress bar that stays indeterminate until the total is known, and its counters. */
export function ActiveImportCard({ active }: Readonly<{ active: ActiveImport }>) {
  const { title, slug, phase, done, total, skipped, startedAt } = active
  const now = useNow(CLOCK_TICK_MS)
  const percent = progressPercent(done, total)

  return (
    <div className='rounded-xl border border-primary/25 bg-primary/[0.06] p-4 sm:p-5'>
      <div className='flex flex-wrap items-start justify-between gap-2'>
        <div className='min-w-0'>
          <p className='truncate font-heading text-lg font-bold text-foreground'>{title}</p>
          <p className='truncate font-mono text-xs text-muted-foreground'>{slug}</p>
        </div>
        <span className='shrink-0 rounded-full bg-primary/15 px-2.5 py-1 text-xs font-semibold text-primary'>{phaseLabel(phase)}</span>
      </div>

      <div className='mt-4'>
        <div className='mb-1.5 flex items-baseline justify-between font-mono text-sm'>
          <span className='text-foreground'>
            {formatCount(done)}
            {total > 0 && <span className='text-muted-foreground'> / {formatCount(total)}</span>}
            <span className='ml-1 text-xs text-muted-foreground'>chapitres</span>
          </span>
          {percent !== null && <span className='text-primary'>{percent}%</span>}
        </div>
        <div className='h-2 overflow-hidden rounded-full bg-secondary'>
          <ProgressBar percent={percent} />
        </div>
      </div>

      <div className='mt-4 flex flex-wrap gap-x-6 gap-y-1 font-mono text-xs text-muted-foreground'>
        <span>
          <span className='text-foreground'>{formatElapsedTime(startedAt, now)}</span> écoulées
        </span>
        {skipped > 0 && (
          <span>
            <span className='text-foreground'>{skipped}</span> sautés
          </span>
        )}
      </div>
    </div>
  )
}
