import type { SliderRange } from '@/modules/preferences'

interface RangeFieldProps {
  label: string
  /** The value as the reader reads it, with its unit. */
  display: string
  value: number
  range: SliderRange
  onChange: (value: number) => void
}

export function RangeField({ label, display, value, range, onChange }: Readonly<RangeFieldProps>) {
  return (
    <div>
      <div className='mb-2 flex items-center justify-between'>
        <span className='text-sm font-medium'>{label}</span>
        <span className='text-xs tabular-nums text-muted-foreground'>{display}</span>
      </div>
      <input
        type='range'
        min={range.min}
        max={range.max}
        step={range.step}
        value={value}
        onChange={(event) => {
          onChange(Number(event.target.value))
        }}
        aria-label={label}
        className='h-1.5 w-full cursor-pointer appearance-none rounded-full bg-secondary accent-primary'
      />
    </div>
  )
}
