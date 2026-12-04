import { cn } from '@/lib/styling/class-names'
import type { LaunchOutcome } from '../lib/launch-outcome.helpers'

export function LaunchMessage({ outcome }: Readonly<{ outcome: LaunchOutcome | null }>) {
  if (outcome === null) return null

  return (
    <p role='status' className={cn('text-sm', outcome.succeeded ? 'text-up' : 'text-destructive')}>
      {outcome.message}
    </p>
  )
}
