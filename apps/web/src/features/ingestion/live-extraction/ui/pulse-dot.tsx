import { cn } from '@/lib/styling/class-names'

/** A dot pulsing in the accent colour, for something running right now; `sizeClass` sets its size. */
export function PulseDot({ sizeClass }: Readonly<{ sizeClass: string }>) {
  return (
    <span className={cn('relative flex', sizeClass)} aria-hidden>
      <span className='absolute inline-flex size-full animate-ping rounded-full bg-primary/70' />
      <span className={cn('relative inline-flex rounded-full bg-primary', sizeClass)} />
    </span>
  )
}
