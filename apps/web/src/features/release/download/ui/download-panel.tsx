import { ArrowUpRight01Icon, Download04Icon } from '@hugeicons/core-free-icons'
import { useQuery } from '@tanstack/react-query'
import { AsyncRegion } from '@/components/async-region/ui/async-region'
import { RegionError } from '@/components/async-region/ui/region-error'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import type { LatestReleaseResponse } from '@/lib/api/schema'
import { latestReleaseQuery } from '../hooks/release.queries'

const NOTE = 'text-sm text-muted-foreground'

function ReleaseLinks({ release }: Readonly<{ release: LatestReleaseResponse }>) {
  return (
    <div className='flex flex-wrap items-center gap-4'>
      {release.apkUrl !== null && (
        <Button asChild size='lg'>
          <a href={release.apkUrl}>
            <Icon icon={Download04Icon} />
            Télécharger la version {release.version}
          </a>
        </Button>
      )}
      {release.notesUrl !== null && (
        <a href={release.notesUrl} className='inline-flex items-center gap-1 text-sm font-semibold text-primary hover:underline'>
          Notes de version
          <Icon icon={ArrowUpRight01Icon} size={16} />
        </a>
      )}
    </div>
  )
}

export function DownloadPanel() {
  const release = useQuery(latestReleaseQuery)

  return (
    <AsyncRegion
      read={release}
      pending={<div role='status' aria-label='Chargement' className='h-11 w-64 animate-pulse rounded-lg bg-muted' />}
      failed={() => (
        <RegionError
          message='La dernière version est introuvable pour le moment.'
          onRetry={() => {
            void release.refetch()
          }}
        />
      )}
      isEmpty={(latest) => latest.version === null}
      empty={<p className={NOTE}>Aucune version de l'app n'est publiée sur ce serveur.</p>}
    >
      {(latest) => <ReleaseLinks release={latest} />}
    </AsyncRegion>
  )
}
