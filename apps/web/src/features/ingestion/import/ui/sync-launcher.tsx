import { RefreshIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { useTriggerSync } from '../hooks/ingestion.mutations'
import { launchOutcome } from '../lib/launch-outcome.helpers'
import { LaunchMessage } from './launch-message'

export function SyncLauncher() {
  const sync = useTriggerSync()

  return (
    <div className='space-y-2'>
      <p className='text-sm font-medium'>Synchronisation complète</p>
      <p className='text-xs text-muted-foreground'>
        Découvre de nouveaux titres et met à jour les chapitres des romans déjà en base. Sans effet si un cycle est déjà en cours.
      </p>
      <Button
        type='button'
        variant='secondary'
        onClick={() => {
          sync.mutate()
        }}
        disabled={sync.isPending}
        data-icon='inline-start'
      >
        <Icon icon={RefreshIcon} size={16} />
        {sync.isPending ? 'Lancement…' : 'Lancer une synchronisation'}
      </Button>
      <LaunchMessage outcome={launchOutcome(sync.data, sync.error)} />
    </div>
  )
}
