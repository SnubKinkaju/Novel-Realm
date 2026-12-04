import { Clock01Icon, InboxIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import type { QueuedImport } from '@/lib/api/schema'

export function ImportQueue({ queue }: Readonly<{ queue: readonly QueuedImport[] }>) {
  return (
    <div className='mt-5'>
      <p className='mb-2 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground'>
        <Icon icon={InboxIcon} size={13} />
        File d'attente · {queue.length}
      </p>
      <ul className='space-y-1.5'>
        {queue.map((queued) => (
          <li key={queued.slug} className='flex items-center justify-between rounded-lg border border-border/70 bg-background/40 px-3 py-2'>
            <span className='font-mono text-sm text-foreground'>{queued.slug}</span>
            <span className='flex items-center gap-1 text-xs text-muted-foreground'>
              <Icon icon={Clock01Icon} size={12} />
              en attente
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}
