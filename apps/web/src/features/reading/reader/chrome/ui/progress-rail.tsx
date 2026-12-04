import { fadedForeground } from '../../screen/lib/reader-colors.helpers'

/** How far the reader is into the chapter: a vertical rail on the left edge and its percentage, on wide screens. */
export function ProgressRail({ progress }: Readonly<{ progress: number }>) {
  return (
    <div className='fixed left-4 top-1/2 z-40 hidden -translate-y-1/2 flex-col items-center gap-2 md:flex'>
      <div className='relative w-1 overflow-hidden rounded-full' style={{ height: '9rem', background: fadedForeground(14) }}>
        <div
          className='absolute inset-x-0 top-0 rounded-full bg-primary transition-[height] duration-150 ease-out motion-reduce:transition-none'
          style={{ height: `${String(progress)}%` }}
        />
      </div>
      <span className='text-[11px] font-medium tabular-nums' style={{ color: 'var(--reader-fg)', opacity: 0.55 }}>
        {Math.round(progress)}%
      </span>
    </div>
  )
}
