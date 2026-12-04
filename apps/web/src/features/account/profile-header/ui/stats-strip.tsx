import { useQuery } from '@tanstack/react-query'
import { Icon } from '@/components/icon/ui/icon'
import { statsQueries } from '@/modules/reading-progress'
import { statTilesOf } from '../lib/stat-tiles.helpers'

const TILE_COUNT = 6

/** The summary of the reader's statistics under the profile header (issue #17); a detailed page is issue #23. */
export function StatsStrip() {
  const stats = useQuery(statsQueries.mine)

  if (stats.isError) return <p className='text-xs text-muted-foreground'>Statistiques indisponibles pour le moment.</p>

  if (stats.isPending) {
    return (
      <div className='grid grid-cols-3 gap-3 md:grid-cols-6' aria-hidden='true'>
        {Array.from({ length: TILE_COUNT }, (_, index) => (
          <div key={index} className='h-20 animate-pulse rounded-lg bg-secondary' />
        ))}
      </div>
    )
  }

  return (
    <dl className='grid grid-cols-3 gap-3 md:grid-cols-6'>
      {statTilesOf(stats.data).map((tile) => (
        <div
          key={tile.label}
          title={tile.title}
          className='flex h-full flex-col items-center justify-between gap-2 rounded-lg border border-border bg-secondary/40 px-3 py-3 text-center'
        >
          <dt className='flex items-start justify-center gap-1.5 text-[11px] font-medium leading-tight text-muted-foreground'>
            <Icon icon={tile.icon} size={13} className='mt-px shrink-0' />
            <span>{tile.label}</span>
          </dt>
          <dd className='font-heading text-xl font-bold leading-none tabular-nums'>{tile.value}</dd>
        </div>
      ))}
    </dl>
  )
}
