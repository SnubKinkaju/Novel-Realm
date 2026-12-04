import { Settings02Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { IngestionPanel } from '@/features/ingestion/import'
import { IngestionStats, LiveExtraction, useIngestionStatus } from '@/features/ingestion/live-extraction'

/**
 * The administration, at /admin: an editorial header with the live figures, the extraction monitor in console style,
 * then the ingestion panel, the first of its modules. The admin middleware guards the route, and the API answers 403 to
 * anyone who is not an administrator.
 */
export function Component() {
  const status = useIngestionStatus()

  return (
    <div className='mx-auto max-w-5xl px-4 py-8 sm:px-6 sm:py-10'>
      <header className='relative mb-8 overflow-hidden rounded-3xl border border-border bg-linear-to-br from-secondary/60 via-card to-card p-6 sm:p-8'>
        <div className='pointer-events-none absolute -right-16 -top-16 size-56 rounded-full bg-primary/10 blur-3xl' />
        <div className='relative flex items-center gap-4'>
          <span className='grid size-12 place-items-center rounded-2xl bg-linear-to-br from-primary to-primary-active text-primary-foreground shadow-lg shadow-primary/30'>
            <Icon icon={Settings02Icon} size={24} />
          </span>
          <div>
            <h1 className='font-heading text-2xl font-extrabold tracking-tight'>Administration</h1>
            <p className='text-sm text-muted-foreground'>Pilotage de l'ingestion et des outils internes.</p>
          </div>
        </div>
        <IngestionStats status={status} />
      </header>

      <div className='mb-6'>
        <LiveExtraction status={status} />
      </div>

      <div className='space-y-6'>
        <IngestionPanel />
      </div>
    </div>
  )
}
