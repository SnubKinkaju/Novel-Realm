import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

interface RailEntryProps {
  label: string
  count: number
  active: boolean
  onClick: () => void
}

/** A shelf in the desktop rail, marked by a bar on its left while on display. */
export function RailItem({ icon, label, count, active, onClick }: Readonly<RailEntryProps & { icon: IconSvgElement }>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-current={active ? 'true' : undefined}
      className={cn(
        'group relative flex w-full items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm transition-colors',
        active
          ? 'bg-foreground/8 font-semibold text-foreground'
          : 'font-medium text-muted-foreground hover:bg-foreground/4 hover:text-foreground',
      )}
    >
      <span
        className={cn('absolute inset-y-2.5 left-0 w-0.5 rounded-full bg-primary transition-opacity', active ? 'opacity-100' : 'opacity-0')}
      />
      <Icon icon={icon} size={17} className={cn('shrink-0', active ? 'text-primary' : 'text-muted-foreground')} />
      <span className='min-w-0 flex-1 truncate text-left'>{label}</span>
      <span className={cn('shrink-0 text-xs tabular-nums', active ? 'text-primary' : 'text-muted-foreground/70')}>{count}</span>
    </button>
  )
}

/** A shelf among the scrolling chips of small screens. */
export function RailChip({ label, count, active, onClick }: Readonly<RailEntryProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-pressed={active}
      className={cn(
        'inline-flex shrink-0 items-center gap-1.5 rounded-full px-3.5 py-2 text-sm font-semibold transition-colors',
        active
          ? 'bg-primary text-primary-foreground shadow-lg shadow-primary/25'
          : 'bg-secondary text-muted-foreground hover:bg-accent hover:text-foreground',
      )}
    >
      <span className='max-w-36 truncate'>{label}</span>
      <span
        className={cn(
          'rounded-full px-1.5 text-xs tabular-nums',
          active ? 'bg-primary-foreground/20 text-primary-foreground' : 'bg-background/60 text-muted-foreground',
        )}
      >
        {count}
      </span>
    </button>
  )
}
