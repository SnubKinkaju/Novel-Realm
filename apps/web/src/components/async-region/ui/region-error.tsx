import { RefreshIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'

interface RegionErrorProps {
  message: string
  /** Offers a retry button when given. */
  onRetry?: (() => void) | undefined
}

/** A read that failed: its message, announced to screen readers, and a way to try again. */
export function RegionError({ message, onRetry }: Readonly<RegionErrorProps>) {
  return (
    <div
      role='alert'
      className='flex flex-wrap items-center justify-between gap-3 rounded-xl border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive'
    >
      <span>{message}</span>
      {onRetry !== undefined && (
        <button
          type='button'
          onClick={onRetry}
          className='inline-flex shrink-0 items-center gap-1.5 rounded-full border border-destructive/40 px-3 py-1 text-xs font-semibold text-destructive transition-colors hover:bg-destructive/15'
        >
          <Icon icon={RefreshIcon} size={14} strokeWidth={2.4} />
          Réessayer
        </button>
      )}
    </div>
  )
}
