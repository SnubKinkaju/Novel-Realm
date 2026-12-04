import { cn } from '@/lib/styling/class-names'

interface ToggleSwitchProps {
  label: string
  checked: boolean
  onChange: (checked: boolean) => void
}

export function ToggleSwitch({ label, checked, onChange }: Readonly<ToggleSwitchProps>) {
  return (
    <button
      type='button'
      role='switch'
      aria-checked={checked}
      onClick={() => {
        onChange(!checked)
      }}
      className='flex w-full items-center justify-between gap-3'
    >
      <span className='text-sm font-medium'>{label}</span>
      <span className={cn('relative h-6 w-11 shrink-0 rounded-full transition-colors', checked ? 'bg-primary' : 'bg-secondary')}>
        <span
          className={cn(
            'absolute top-0.5 size-5 rounded-full bg-foreground transition-transform motion-reduce:transition-none',
            checked ? 'translate-x-5' : 'translate-x-0.5',
          )}
        />
      </span>
    </button>
  )
}
