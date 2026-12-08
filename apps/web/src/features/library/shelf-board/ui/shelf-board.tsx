import { useState } from 'react'
import type { ReactNode } from 'react'
import type { ShelfRowResponse } from '@/lib/api/schema'
import { remainingByNovel, statusCounts } from '../lib/shelf-board.helpers'
import { useShelfBoard } from '../hooks/use-shelf-board'
import { BoardItems } from './board-items'
import { BoardEmptyState, BoardSkeleton, LoadError } from './board-states'
import { BoardToolbar } from './board-toolbar'
import { LibrarySelection } from '@/features/library/selection'
import { StatusFilter } from './status-filter'

interface ShelfBoardProps {
  active: 'all' | 'uncategorized' | number
  title: string
  shelves: readonly ShelfRowResponse[]
  actions?: ReactNode
}

export function ShelfBoard({ active, title, shelves, actions }: Readonly<ShelfBoardProps>) {
  const board = useShelfBoard(active)
  const [selection, setSelection] = useState(false)
  const { data, error } = board.result

  const rows = data?.items.content ?? []
  const counts = statusCounts(data)
  const remaining = remainingByNovel(rows)

  return (
    <>
      <div className='flex flex-wrap items-baseline gap-3'>
        <h2 className='font-heading text-2xl font-bold'>{title}</h2>
        {data && (
          <p className='text-muted-foreground'>
            {data.items.totalElements} résultat{data.items.totalElements > 1 ? 's' : ''} sur {data.scopeTotal}
          </p>
        )}
        {actions}
      </div>
      <BoardToolbar
        search={board.q}
        onSearch={(value) => void board.update({ q: value, page: 0 })}
        sort={board.sort}
        onSort={(value) => void board.update({ sort: value, page: 0 })}
        view={board.view}
        onView={board.setView}
      />
      <StatusFilter value={board.status} counts={counts} onChange={(value) => void board.update({ status: value, page: 0 })} />
      <div className='flex gap-4 py-3'>
        <label>
          <input
            type='checkbox'
            checked={board.unread}
            onChange={(event) => void board.update({ unread: event.target.checked, page: 0 })}
          />{' '}
          Chapitres non lus
        </label>
        {rows.length > 0 && (
          <button
            onClick={() => {
              setSelection(true)
            }}
          >
            Sélectionner
          </button>
        )}
      </div>
      {error && <LoadError message={error.message} />}
      {board.result.isLoading && <BoardSkeleton />}
      {data &&
        (rows.length === 0 ? (
          <BoardEmptyState
            isAll={active === 'all'}
            filtered={board.unread || board.q !== '' || board.status !== null}
            onReset={board.reset}
          />
        ) : (
          <BoardItems items={rows} view={board.view} remainingByNovel={remaining} />
        ))}
      {data && data.items.totalPages > 1 && (
        <div className='flex items-center justify-center gap-4 py-4'>
          <button disabled={board.page === 0} onClick={() => void board.update({ page: board.page - 1 })}>
            Précédent
          </button>
          {board.page + 1} / {data.items.totalPages}
          <button disabled={board.page + 1 >= data.items.totalPages} onClick={() => void board.update({ page: board.page + 1 })}>
            Suivant
          </button>
        </div>
      )}
      {selection && (
        <LibrarySelection
          key={board.page}
          items={rows}
          shelves={shelves}
          onClose={() => {
            setSelection(false)
          }}
        />
      )}
    </>
  )
}
