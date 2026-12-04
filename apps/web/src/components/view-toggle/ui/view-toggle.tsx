import { GridViewIcon, ListViewIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

/** How a list of novels is laid out: posters in a grid, or one row each. */
export type ViewMode = 'grid' | 'list'

interface ViewToggleProps {
  view: ViewMode
  onChange: (view: ViewMode) => void
}

const VIEW_MODES: { mode: ViewMode; icon: IconSvgElement; label: string }[] = [
  { mode: 'grid', icon: GridViewIcon, label: 'Vue grille' },
  { mode: 'list', icon: ListViewIcon, label: 'Vue liste' },
]

/** The pair of buttons that switches a list of novels between its grid and its list layout. */
export function ViewToggle({ view, onChange }: Readonly<ViewToggleProps>) {
  return (
    <div className='flex shrink-0 items-center gap-1 rounded-xl bg-secondary p-1'>
      {VIEW_MODES.map(({ mode, icon, label }) => (
        <button
          key={mode}
          type='button'
          onClick={() => {
            onChange(mode)
          }}
          aria-label={label}
          aria-pressed={view === mode}
          className={cn(
            'grid size-8 place-items-center rounded-lg transition-colors',
            view === mode ? 'bg-background text-foreground shadow' : 'text-muted-foreground hover:text-foreground',
          )}
        >
          <Icon icon={icon} size={17} />
        </button>
      ))}
    </div>
  )
}
