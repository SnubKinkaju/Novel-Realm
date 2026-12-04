import type { ReactNode } from 'react'
import type { LibraryEntryResponse, NovelResponse } from '@/lib/api/schema'
import { useShelfBoard, type ShelfBoardState } from '../hooks/use-shelf-board'
import { BoardItems } from './board-items'
import { BoardEmptyState, BoardSkeleton, LoadError } from './board-states'
import { BoardToolbar } from './board-toolbar'
import { StatusFilter } from './status-filter'

const NO_ENTRIES: LibraryEntryResponse[] = []

interface ShelfBoardProps {
  /** The name of the shelf on display, or of the whole library. */
  title: string
  /** The board shows the whole library rather than one shelf. */
  isAll: boolean
  novels: readonly NovelResponse[]
  /** The library, undefined while it loads. */
  entries: readonly LibraryEntryResponse[] | undefined
  remainingByNovel: ReadonlyMap<number, number>
  libraryError: Error | null
  categoriesError: Error | null
  /** The actions on the shelf on display. */
  actions?: ReactNode
}

interface BoardContentProps {
  board: ShelfBoardState
  isAll: boolean
  loading: boolean
  libraryError: Error | null
  remainingByNovel: ReadonlyMap<number, number>
}

function BoardContent({ board, isAll, loading, libraryError, remainingByNovel }: Readonly<BoardContentProps>) {
  if (isAll && libraryError !== null) return <LoadError message={`Impossible de charger votre bibliothèque : ${libraryError.message}`} />

  if (loading) return <BoardSkeleton />

  if (board.items.length === 0) return <BoardEmptyState isAll={isAll} filtered={board.filtered} onReset={board.resetFilters} />

  return <BoardItems items={board.items} view={board.view} remainingByNovel={remainingByNovel} />
}

/** The novels of the library or of one shelf, with their search, status filter, sort and view. */
export function ShelfBoard({
  title,
  isAll,
  novels,
  entries,
  remainingByNovel,
  libraryError,
  categoriesError,
  actions,
}: Readonly<ShelfBoardProps>) {
  const board = useShelfBoard({ novels, entries: entries ?? NO_ENTRIES, remainingByNovel })
  const loading = entries === undefined
  const count = board.items.length

  return (
    <>
      {categoriesError !== null && (
        <LoadError message={`Impossible de charger vos étagères : ${categoriesError.message}`} className='mb-4' />
      )}

      <div className='flex flex-wrap items-center justify-between gap-3'>
        <div className='flex items-baseline gap-2.5'>
          <h2 className='font-heading text-xl font-bold tracking-tight'>{title}</h2>
          {!loading && (
            <span className='text-sm tabular-nums text-muted-foreground'>
              {count} roman{count > 1 ? 's' : ''}
            </span>
          )}
        </div>
        {actions}
      </div>

      <BoardToolbar
        search={board.search}
        onSearch={board.setSearch}
        sort={board.sort}
        onSort={board.setSort}
        view={board.view}
        onView={board.setView}
      />
      <StatusFilter value={board.statusFilter} counts={board.statusCounts} onChange={board.setStatusFilter} />

      <div className='mt-6'>
        <BoardContent board={board} isAll={isAll} loading={loading} libraryError={libraryError} remainingByNovel={remainingByNovel} />
      </div>
    </>
  )
}
