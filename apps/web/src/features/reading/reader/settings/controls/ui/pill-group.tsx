import type { ReactNode } from 'react'
import { cn } from '@/lib/styling/class-names'

export interface PillOption<T> {
  label: ReactNode
  value: T
}

interface PillGroupProps<T> {
  options: readonly PillOption<T>[]
  value: T
  onChange: (value: T) => void
  columns: 2 | 3
}

const COLUMNS = { 2: 'grid-cols-2', 3: 'grid-cols-3' } as const

/** A row of buttons of which one is chosen, like radio buttons. */
export function PillGroup<T extends string | number | boolean>({ options, value, onChange, columns }: Readonly<PillGroupProps<T>>) {
  return (
    <div className={cn('grid gap-2', COLUMNS[columns])}>
      {options.map((option) => (
        <button
          key={String(option.value)}
          type='button'
          aria-pressed={option.value === value}
          onClick={() => {
            onChange(option.value)
          }}
          className={cn(
            'inline-flex items-center justify-center gap-1.5 rounded-lg border px-2 py-2 text-sm font-medium transition-colors',
            option.value === value
              ? 'border-primary bg-primary/12 text-foreground'
              : 'border-border text-muted-foreground hover:bg-secondary hover:text-foreground',
          )}
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}
