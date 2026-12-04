import type { ReadingStatus } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { READING_STATUS, READING_STATUS_ORDER } from '@/modules/shelving'
import type { StatusFilter as StatusFilterValue } from '../types/shelf-board.types'

interface StatusPillProps {
  active: boolean
  onClick: () => void
  label: string
  dot?: string
  count?: number
}

function StatusPill({ active, onClick, label, dot, count }: Readonly<StatusPillProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-pressed={active}
      className={cn(
        'inline-flex shrink-0 items-center gap-1.5 rounded-full border px-3 py-1.5 text-sm font-medium transition-colors',
        active
          ? 'border-primary bg-primary/12 text-foreground'
          : 'border-border text-muted-foreground hover:bg-secondary hover:text-foreground',
      )}
    >
      {dot !== undefined && <span className={cn('size-2 rounded-full', dot)} />}
      {label}
      {count !== undefined && (
        <span className={cn('tabular-nums text-xs', active ? 'text-primary' : 'text-muted-foreground/70')}>{count}</span>
      )}
    </button>
  )
}

interface StatusFilterProps {
  value: StatusFilterValue
  counts: ReadonlyMap<ReadingStatus, number>
  onChange: (value: StatusFilterValue) => void
}

/** One pill per reading status with its count; choosing the current pill again shows every status. */
export function StatusFilter({ value, counts, onChange }: Readonly<StatusFilterProps>) {
  return (
    <div className='no-scrollbar mt-3 flex gap-2 overflow-x-auto'>
      <StatusPill
        active={value === null}
        onClick={() => {
          onChange(null)
        }}
        label='Tous les statuts'
      />
      {READING_STATUS_ORDER.map((status) => (
        <StatusPill
          key={status}
          active={value === status}
          onClick={() => {
            onChange(value === status ? null : status)
          }}
          label={READING_STATUS[status].label}
          dot={READING_STATUS[status].dot}
          count={counts.get(status) ?? 0}
        />
      ))}
    </div>
  )
}
