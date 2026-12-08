import { useQuery } from '@tanstack/react-query'
import { parseAsString, useQueryStates } from 'nuqs'
import { useEffect, useState } from 'react'
import {
  CategoryActions,
  CategoryRail,
  CreateCategoryModal,
  DeleteCategoryModal,
  RenameCategoryModal,
  type ActiveShelf,
} from '@/features/library/categories'
import { ContinueShelf } from '@/modules/reading-progress'
import { AddDestination, ShelfManager } from '@/features/library/manage'
import { LibraryHero } from '@/features/library/overview'
import { ShelfBoard } from '@/features/library/shelf-board'
import type { ShelfRowResponse } from '@/lib/api/schema'
import { shelfSummaryQuery } from '@/modules/shelving'

type Dialog = 'create' | 'rename' | 'delete' | 'manage' | null
const params = { shelf: parseAsString.withDefault('all'), page: parseAsString }

export function Component() {
  const summary = useQuery(shelfSummaryQuery)
  const [query, update] = useQueryStates(params)
  const [dialog, setDialog] = useState<Dialog>(null)
  const [editing, setEditing] = useState<ShelfRowResponse | null>(null)

  const categories = summary.data?.categories ?? []
  const personal = categories.find((item) => String(item.id) === query.shelf)
  const computed = query.shelf === 'uncategorized' && (summary.data?.uncategorizedCount ?? 0) > 0 ? 'uncategorized' : 'all'
  const active: ActiveShelf = personal?.id ?? computed

  useEffect(() => {
    if (summary.data !== undefined && String(active) !== query.shelf) void update({ shelf: String(active), page: null })
  }, [active, query.shelf, summary.data, update])

  const close = () => {
    setDialog(null)
  }

  function edit(shelf: ShelfRowResponse, action: 'rename' | 'delete') {
    setEditing(shelf)
    setDialog(action)
  }

  return (
    <>
      <LibraryHero
        followedCount={summary.data?.allCount ?? 0}
        categoryCount={categories.length}
        remainingCount={summary.data?.unreadChapters ?? 0}
      />
      <div className='mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:grid lg:grid-cols-[230px_minmax(0,1fr)] lg:gap-10'>
        <div className='grid content-start gap-4'>
          <CategoryRail
            categories={categories}
            active={active}
            totalCount={summary.data?.allCount ?? 0}
            uncategorizedCount={summary.data?.uncategorizedCount ?? 0}
            onSelect={(shelf) => void update({ shelf: String(shelf), page: null })}
            onCreateClick={() => {
              setDialog('create')
            }}
          />
          <button
            className='rounded-md border p-2'
            onClick={() => {
              setDialog('manage')
            }}
          >
            Gérer les étagères
          </button>
          <AddDestination shelves={categories} />
        </div>
        <div className='mt-6 min-w-0 lg:mt-0'>
          {summary.error && <p role='alert'>{summary.error.message}</p>}
          <ContinueShelf scope='LIBRARY' />
          <ShelfBoard
            key={active}
            active={active}
            shelves={categories}
            title={personal?.name ?? (active === 'all' ? 'Tous les romans' : 'Sans étagère')}
            actions={
              personal && (
                <CategoryActions
                  onRename={() => {
                    edit(personal, 'rename')
                  }}
                  onDelete={() => {
                    edit(personal, 'delete')
                  }}
                />
              )
            }
          />
        </div>
      </div>
      {dialog === 'manage' && summary.data && (
        <ShelfManager
          summary={summary.data}
          onClose={close}
          onCreate={() => {
            setDialog('create')
          }}
          onRename={(shelf) => {
            edit(shelf, 'rename')
          }}
          onDelete={(shelf) => {
            edit(shelf, 'delete')
          }}
        />
      )}
      <CreateCategoryModal open={dialog === 'create'} onClose={close} />
      <RenameCategoryModal category={editing} open={dialog === 'rename'} onClose={close} />
      <DeleteCategoryModal
        category={editing}
        open={dialog === 'delete'}
        onClose={close}
        onDeleted={() => {
          close()

          if (editing?.id === active) void update({ shelf: 'all', page: null })
        }}
      />
    </>
  )
}
