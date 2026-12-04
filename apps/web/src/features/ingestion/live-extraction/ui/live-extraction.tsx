import type { IngestionStatusResponse } from '@/lib/api/schema'
import { extractionStateLabel } from '../lib/ingestion-status.helpers'
import { ActiveImportCard } from './active-import-card'
import { ImportQueue } from './import-queue'
import { PulseDot } from './pulse-dot'

function StatusDot({ running }: Readonly<{ running: boolean }>) {
  if (!running) return <span className='size-2.5 rounded-full bg-muted-foreground/40' aria-hidden />

  return <PulseDot sizeClass='size-2.5' />
}

/**
 * The live monitor of the extraction, in console style: the running import with its progress, then the queue. Until the
 * first status arrives it shows the idle state.
 */
export function LiveExtraction({ status }: Readonly<{ status: IngestionStatusResponse | undefined }>) {
  const active = status?.active ?? null
  const queue = status?.queue ?? []

  return (
    <section className='rounded-2xl border border-border bg-card'>
      <div className='flex items-center justify-between border-b border-border px-5 py-4 sm:px-6'>
        <div className='flex items-center gap-2.5'>
          <StatusDot running={active !== null} />
          <h2 className='font-heading text-base font-bold'>Extraction en direct</h2>
        </div>
        <span className='font-mono text-xs text-muted-foreground'>{extractionStateLabel(status)}</span>
      </div>

      <div className='p-5 sm:p-6'>
        {active === null ? (
          <p className='py-6 text-center text-sm text-muted-foreground'>
            Aucune extraction en cours. Lance un import pour la voir apparaître ici.
          </p>
        ) : (
          <ActiveImportCard active={active} />
        )}
        {queue.length > 0 && <ImportQueue queue={queue} />}
      </div>
    </section>
  )
}
