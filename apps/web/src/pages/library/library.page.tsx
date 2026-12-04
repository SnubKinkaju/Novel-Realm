import { useQuery } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import {
  CategoryActions,
  CategoryRail,
  CreateCategoryModal,
  DeleteCategoryModal,
  RenameCategoryModal,
  type ActiveShelf,
} from '@/features/library/categories'
import { LibraryHero } from '@/features/library/overview'
import { ShelfBoard } from '@/features/library/shelf-board'
import type { CategoryDetailResponse, NovelResponse } from '@/lib/api/schema'
import { useProgressSummary } from '@/modules/reading-progress'
import { categoriesQuery, libraryEntriesQuery } from '@/modules/shelving'

type ShelfDialog = 'create' | 'rename' | 'delete' | null

const NO_CATEGORIES: CategoryDetailResponse[] = []
const NO_NOVELS: NovelResponse[] = []

/** The chapters left to read across the followed novels; a novel the reader never opened counts none. */
function sumRemaining(novels: readonly NovelResponse[], remainingByNovel: ReadonlyMap<number, number>): number {
  return novels.reduce((sum, novel) => sum + (remainingByNovel.get(novel.id) ?? 0), 0)
}

/** The library: the followed novels, sorted onto the reader's shelves, with the dialogs that manage the shelves. */
export function Component() {
  const library = useQuery(libraryEntriesQuery)
  const categoryList = useQuery(categoriesQuery)
  const { remainingByNovel } = useProgressSummary()
  const categories = categoryList.data ?? NO_CATEGORIES

  const [active, setActive] = useState<ActiveShelf>('all')
  const [dialog, setDialog] = useState<ShelfDialog>(null)
  const activeCategory = active === 'all' ? null : (categories.find((category) => category.id === active) ?? null)
  const followedNovels = useMemo(() => (library.data ?? []).map((entry) => entry.novel), [library.data])
  const shownNovels = active === 'all' ? followedNovels : (activeCategory?.novels ?? NO_NOVELS)

  const closeDialog = () => {
    setDialog(null)
  }

  return (
    <>
      <LibraryHero
        followedCount={followedNovels.length}
        categoryCount={categories.length}
        remainingCount={sumRemaining(followedNovels, remainingByNovel)}
      />

      <div className='mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:grid lg:grid-cols-[230px_minmax(0,1fr)] lg:gap-10'>
        <CategoryRail
          categories={categories}
          active={active}
          totalCount={followedNovels.length}
          onSelect={setActive}
          onCreateClick={() => {
            setDialog('create')
          }}
        />

        <div className='mt-6 min-w-0 lg:mt-0'>
          <ShelfBoard
            title={activeCategory?.name ?? 'Tous les romans'}
            isAll={active === 'all'}
            novels={shownNovels}
            entries={library.data}
            remainingByNovel={remainingByNovel}
            libraryError={library.error}
            categoriesError={categoryList.error}
            actions={
              activeCategory !== null && (
                <CategoryActions
                  onRename={() => {
                    setDialog('rename')
                  }}
                  onDelete={() => {
                    setDialog('delete')
                  }}
                />
              )
            }
          />
        </div>
      </div>

      <CreateCategoryModal open={dialog === 'create'} onClose={closeDialog} />
      <RenameCategoryModal category={activeCategory} open={dialog === 'rename'} onClose={closeDialog} />
      <DeleteCategoryModal
        category={activeCategory}
        open={dialog === 'delete'}
        onClose={closeDialog}
        onDeleted={() => {
          closeDialog()
          setActive('all')
        }}
      />
    </>
  )
}
