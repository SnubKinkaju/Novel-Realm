import type { ReadingStatus } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { READING_STATUS, READING_STATUS_ORDER } from '../constants/reading-status.constants'
import { MenuSectionLabel } from './menu-section-label'

interface ReadingStatusPickerProps {
  current: ReadingStatus
  onChange: (status: ReadingStatus) => void
}

export function ReadingStatusPicker({ current, onChange }: Readonly<ReadingStatusPickerProps>) {
  return (
    <div className='border-t border-border px-2.5 py-2.5'>
      <MenuSectionLabel>Statut de lecture</MenuSectionLabel>
      <div className='mt-1.5 grid grid-cols-2 gap-1.5'>
        {READING_STATUS_ORDER.map((status) => (
          <button
            key={status}
            type='button'
            onClick={() => {
              if (status !== current) onChange(status)
            }}
            aria-pressed={status === current}
            className={cn(
              'inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition-colors',
              status === current
                ? 'border-primary/60 bg-primary/12 text-foreground'
                : 'border-border text-muted-foreground hover:bg-secondary hover:text-foreground',
            )}
          >
            <span className={cn('size-1.5 rounded-full', READING_STATUS[status].dot)} />
            {READING_STATUS[status].label}
          </button>
        ))}
      </div>
    </div>
  )
}
