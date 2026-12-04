import { DatabaseIcon, FlashIcon, InboxIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import type { IngestionStatusResponse } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { queueSizeLabel } from '../lib/ingestion-status.helpers'
import { PulseDot } from './pulse-dot'

// The one source the API imports from.
const SOURCE_NAME = 'chikari'

interface StatCardProps {
  icon: IconSvgElement
  label: string
  value: string
  live?: boolean
  className?: string
}

function StatCard({ icon, label, value, live = false, className }: Readonly<StatCardProps>) {
  return (
    <div className={cn('rounded-xl border border-border bg-background/40 p-3.5', className)}>
      <div className='flex items-center gap-1.5 text-xs font-medium text-muted-foreground'>
        <Icon icon={icon} size={14} />
        {label}
      </div>
      <div className='mt-1 flex items-center gap-2'>
        {live && <PulseDot sizeClass='size-2' />}
        <span className='font-heading text-base font-bold text-foreground'>{value}</span>
      </div>
    </div>
  )
}

export function IngestionStats({ status }: Readonly<{ status: IngestionStatusResponse | undefined }>) {
  const running = status?.active != null

  return (
    <div className='relative mt-6 grid grid-cols-2 gap-3 sm:grid-cols-3'>
      <StatCard icon={FlashIcon} label='Extraction' value={running ? 'En cours' : 'Au repos'} live={running} />
      <StatCard icon={InboxIcon} label="File d'attente" value={queueSizeLabel(status?.queue.length ?? 0)} />
      <StatCard icon={DatabaseIcon} label='Source' value={SOURCE_NAME} className='col-span-2 sm:col-span-1' />
    </div>
  )
}
