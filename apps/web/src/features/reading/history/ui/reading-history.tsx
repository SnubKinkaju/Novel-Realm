import { useState } from 'react'
import { Button } from '@/components/primitives/button'
import { useClearHistory, useClearNovelHistory } from '../hooks/history.mutations'
import { useHistoryBrowser } from '../hooks/use-history-browser'
import { useNovelFilterOptions } from '../hooks/use-novel-filter-options'
import { ClearHistoryDialog, type HistoryClearing } from './clear-history-dialog'
import { HistoryEntries } from './history-entries'
import { HistoryFilters } from './history-filters'

/** The chapters the reader opened, read or started, page by page: sorted, filtered by novel, resumed or cleared. */
export function ReadingHistory() {
  const { data, error, sort, setSort, novelId, setNovelId, page, setPage } = useHistoryBrowser()
  const novelOptions = useNovelFilterOptions(data?.content)
  const [clearing, setClearing] = useState<HistoryClearing | null>(null)
  const clearAll = useClearHistory().mutate
  const clearNovel = useClearNovelHistory().mutate

  function confirmClearing(confirmed: HistoryClearing) {
    if (confirmed.kind === 'all') {
      clearAll(undefined, {
        onSuccess: () => {
          setNovelId(null)
          setClearing(null)
        },
      })
    } else {
      clearNovel(confirmed.novelId, {
        onSuccess: () => {
          setPage(0)
          setClearing(null)
        },
      })
    }
  }

  return (
    <>
      <div className='mx-auto max-w-4xl px-6 py-10'>
        <header className='mb-6 flex flex-wrap items-end justify-between gap-3'>
          <div>
            <h1 className='text-2xl font-bold tracking-tight'>Historique de lecture</h1>
            <p className='mt-1 text-sm text-muted-foreground'>Les chapitres que vous avez ouverts, les plus récents d'abord.</p>
          </div>
          {data !== undefined && data.totalElements > 0 && (
            <Button
              variant='destructive'
              size='sm'
              onClick={() => {
                setClearing({ kind: 'all' })
              }}
            >
              Tout vider
            </Button>
          )}
        </header>

        <HistoryFilters sort={sort} onSortChange={setSort} novelId={novelId} novelOptions={novelOptions} onNovelChange={setNovelId} />

        <HistoryEntries
          history={data}
          error={error}
          filtered={novelId !== null}
          page={page}
          onPageChange={setPage}
          onClearNovel={(clearedId, title) => {
            setClearing({ kind: 'novel', novelId: clearedId, title })
          }}
        />
      </div>

      <ClearHistoryDialog
        clearing={clearing}
        onCancel={() => {
          setClearing(null)
        }}
        onConfirm={confirmClearing}
      />
    </>
  )
}
