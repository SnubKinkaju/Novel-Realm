import type { PageResponseHistoryEntryResponse } from '@/lib/api/schema'
import { HistoryPagination } from './history-pagination'
import { HistoryRow } from './history-row'

interface HistoryEntriesProps {
  history: PageResponseHistoryEntryResponse | undefined
  error: Error | null
  filtered: boolean
  page: number
  onPageChange: (page: number) => void
  onClearNovel: (novelId: number, title: string) => void
}

/** The page of the history: loading, failed, empty, or its rows and their pagination. */
export function HistoryEntries({ history, error, filtered, page, onPageChange, onClearNovel }: Readonly<HistoryEntriesProps>) {
  if (error !== null) {
    return (
      <p className='rounded-md border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive'>
        Impossible de charger l'historique : {error.message}
      </p>
    )
  }

  if (history === undefined) return <p className='text-sm text-muted-foreground'>Chargement…</p>

  if (history.content.length === 0) {
    return (
      <p className='text-sm text-muted-foreground'>
        {filtered ? 'Aucune lecture pour ce roman.' : 'Votre historique est vide. Ouvrez un chapitre pour le remplir.'}
      </p>
    )
  }

  return (
    <>
      <ul className='divide-y divide-border rounded-lg border border-border'>
        {history.content.map((entry) => (
          <HistoryRow
            key={entry.chapterId}
            entry={entry}
            onClearNovel={() => {
              onClearNovel(entry.novelId, entry.novelTitle)
            }}
          />
        ))}
      </ul>

      {history.totalPages > 1 && (
        <HistoryPagination page={page} shownPage={history.page} totalPages={history.totalPages} onPageChange={onPageChange} />
      )}
    </>
  )
}
