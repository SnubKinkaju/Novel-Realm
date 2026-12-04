import { SparklesIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { ImportNovelForm } from './import-novel-form'
import { SyncLauncher } from './sync-launcher'

/**
 * The ingestion panel of the administration: import one novel from the source, or start a full synchronisation. The
 * API runs both in the background and answers 202 at once; the live monitor shows the progress.
 */
export function IngestionPanel() {
  return (
    <section className='rounded-2xl border border-border bg-card'>
      <div className='flex items-start gap-3 border-b border-border p-5 sm:p-6'>
        <span className='grid size-10 shrink-0 place-items-center rounded-xl bg-primary/15 text-primary'>
          <Icon icon={SparklesIcon} size={20} />
        </span>
        <div>
          <h2 className='font-heading text-base font-bold'>Ingestion</h2>
          <p className='mt-0.5 text-sm text-muted-foreground'>
            Rapatrie les light novels depuis la source. Le job planifié tourne seul ; ici, tu peux forcer un titre ou lancer une
            synchronisation à la demande.
          </p>
        </div>
      </div>

      <div className='space-y-6 p-5 sm:p-6'>
        <ImportNovelForm />
        <div className='h-px bg-border' />
        <SyncLauncher />
      </div>
    </section>
  )
}
