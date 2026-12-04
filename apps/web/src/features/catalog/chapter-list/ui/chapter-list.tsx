import { useState } from 'react'
import { AsyncRegion, type RegionRead } from '@/components/async-region/ui/async-region'
import type { Chapter } from '@/lib/novels/novel.types'
import { useChapterSelection } from '../hooks/use-chapter-selection'
import { visibleChapters } from '../lib/chapter-filter.helpers'
import type { ChapterActions, SortDirection } from '../types/chapter-list.types'
import { ChapterRow, SelectableChapterRow } from './chapter-row'
import { ChapterSelectionBar } from './chapter-selection-bar'
import { ChapterToolbar } from './chapter-toolbar'

interface ChapterListProps extends ChapterActions {
  novelId: number
  chapters: RegionRead<Chapter[]>
  readIds: ReadonlySet<number>
  favoriteIds: ReadonlySet<number>
}

const NOTE_CLASS = 'text-sm text-muted-foreground'

/**
 * The table of contents of a novel: a search on number or title, both orders, favourite and read marks per chapter,
 * and a selection mode to mark many chapters at once (all of them, or from one chapter onwards).
 */
export function ChapterList({
  novelId,
  chapters,
  readIds,
  favoriteIds,
  onToggleRead,
  onToggleFavorite,
  onMarkBatch,
}: Readonly<ChapterListProps>) {
  const [search, setSearch] = useState('')
  const [direction, setDirection] = useState<SortDirection>('asc')
  const shown = visibleChapters(chapters.data ?? [], search, direction)
  const selection = useChapterSelection(shown.map((chapter) => chapter.id))

  const markSelected = async (read: boolean) => {
    if (selection.selected.size === 0) return
    await onMarkBatch([...selection.selected], read)
    selection.exit()
  }

  return (
    <section className='border-t border-border pt-6'>
      <ChapterToolbar
        count={chapters.data?.length}
        search={search}
        onSearchChange={setSearch}
        direction={direction}
        onFlipDirection={() => {
          setDirection((current) => (current === 'asc' ? 'desc' : 'asc'))
        }}
        selecting={selection.active}
        onStartSelecting={selection.enter}
        onStopSelecting={selection.exit}
      />

      {selection.active && (
        <ChapterSelectionBar
          selectedCount={selection.selected.size}
          allSelected={selection.allSelected}
          onToggleAll={selection.toggleAll}
          onMark={(read) => void markSelected(read)}
        />
      )}

      <AsyncRegion
        read={chapters}
        pending={<p className={NOTE_CLASS}>Chargement…</p>}
        failed={(error) => <p className='text-sm text-destructive'>Impossible de charger les chapitres : {error.message}</p>}
        isEmpty={(list) => list.length === 0}
        empty={<p className={NOTE_CLASS}>Aucun chapitre pour le moment.</p>}
      >
        {() =>
          shown.length === 0 ? (
            <p className={NOTE_CLASS}>Aucun chapitre ne correspond à « {search} ».</p>
          ) : (
            <ul className='divide-y divide-border overflow-hidden rounded-xl border border-border'>
              {shown.map((chapter, position) => {
                const marks = { chapter, isRead: readIds.has(chapter.id), isFavorite: favoriteIds.has(chapter.id) }

                return selection.active ? (
                  <SelectableChapterRow
                    key={chapter.id}
                    {...marks}
                    isSelected={selection.selected.has(chapter.id)}
                    onToggle={() => {
                      selection.toggle(chapter.id)
                    }}
                    onSelectFrom={() => {
                      selection.selectFrom(position)
                    }}
                  />
                ) : (
                  <ChapterRow
                    key={chapter.id}
                    novelId={novelId}
                    {...marks}
                    onToggleRead={onToggleRead}
                    onToggleFavorite={onToggleFavorite}
                  />
                )
              })}
            </ul>
          )
        }
      </AsyncRegion>
    </section>
  )
}
