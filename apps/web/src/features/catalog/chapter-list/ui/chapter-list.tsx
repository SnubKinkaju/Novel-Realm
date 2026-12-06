import { AsyncRegion, type RegionRead } from '@/components/async-region/ui/async-region'
import type { useChapterSettings } from '@/modules/reading-progress'
import type { Chapter } from '@/lib/novels/novel.types'
import { useChapterMarking } from '../hooks/use-chapter-marking'
import { useChapterSelection } from '../hooks/use-chapter-selection'
import { useChapterView } from '../hooks/use-chapter-view'
import { isMarkFiltered, startedPercent } from '../lib/chapter-filter.helpers'
import { selectionRequest, upToRequest } from '../lib/chapter-marks.helpers'
import type { ChapterActions, ChapterMarks, ChapterView } from '../types/chapter-list.types'
import { ChapterFilterBar, ChapterViewControls } from './chapter-filter-bar'
import { ChapterRow, SelectableChapterRow } from './chapter-row'
import { ChapterSelectionBar } from './chapter-selection-bar'
import { ChapterToolbar } from './chapter-toolbar'
import { MarkConfirmDialog } from './mark-confirm-dialog'

interface ChapterListProps extends ChapterActions, ChapterMarks {
  novelId: number
  chapters: RegionRead<Chapter[]>
  settings: ReturnType<typeof useChapterSettings>
}

interface ChapterRowsProps extends Pick<ChapterActions, 'onToggleRead' | 'onToggleFavorite'> {
  novelId: number
  shown: Chapter[]
  numberOnly: boolean
  marks: ChapterMarks
  selection: ReturnType<typeof useChapterSelection>
  onMarkUpTo: (chapter: Chapter) => void
}

interface NoMatchProps {
  view: ChapterView
  onClear: () => void
}

const NO_CHAPTERS: Chapter[] = []

const NOTE_CLASS = 'text-sm text-muted-foreground'

/** No chapter left by the search alone names it; with a filter, the list offers to clear them. */
function NoMatch({ view, onClear }: Readonly<NoMatchProps>) {
  if (!isMarkFiltered(view.filter)) return <p className={NOTE_CLASS}>Aucun chapitre ne correspond à « {view.search} ».</p>

  return (
    <p className={NOTE_CLASS}>
      Aucun chapitre ne correspond à ces filtres.{' '}
      <button type='button' onClick={onClear} className='font-medium text-primary hover:underline'>
        Réinitialiser les filtres
      </button>
    </p>
  )
}

function ChapterRows({
  novelId,
  shown,
  marks,
  numberOnly,
  selection,
  onToggleRead,
  onToggleFavorite,
  onMarkUpTo,
}: Readonly<ChapterRowsProps>) {
  return (
    <ul className='divide-y divide-border overflow-hidden rounded-xl border border-border'>
      {shown.map((chapter, position) => {
        const progress = marks.progressById.get(chapter.id)
        const rowMarks = {
          chapter,
          numberOnly,
          isRead: progress?.read === true,
          isFavorite: marks.favoriteIds.has(chapter.id),
          startedPercent: startedPercent(progress),
        }

        return selection.active ? (
          <SelectableChapterRow
            key={chapter.id}
            {...rowMarks}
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
            {...rowMarks}
            onToggleRead={onToggleRead}
            onToggleFavorite={onToggleFavorite}
            onMarkUpTo={() => {
              onMarkUpTo(chapter)
            }}
          />
        )
      })}
    </ul>
  )
}

/**
 * The table of contents of a novel: a search on number or title, both orders, filters on the read state and the
 * favourites, where the reader stands in each chapter, and marks per chapter, up to a chapter, or on a selection.
 * Marking up to a chapter follows the whole order of the novel, the filters aside, and says how many it changed.
 */
export function ChapterList({ novelId, chapters, progressById, favoriteIds, settings, ...actions }: Readonly<ChapterListProps>) {
  const all = chapters.data ?? NO_CHAPTERS
  const marks = { progressById, favoriteIds }
  const list = useChapterView(all, marks, settings)
  const selection = useChapterSelection(list.shown.map((chapter) => chapter.id))
  const marking = useChapterMarking(actions.onMarkBatch)

  const filtered = list.view.search.trim() !== '' || isMarkFiltered(list.view.filter)
  const shownIds = new Set(list.shown.map((chapter) => chapter.id))

  return (
    <section className='border-t border-border pt-6'>
      <ChapterToolbar
        count={chapters.data?.length}
        search={list.view.search}
        onSearchChange={list.setSearch}
        direction={list.view.direction}
        onFlipDirection={list.flipDirection}
        sortDisabled={settings.busy}
        selecting={selection.active}
        onStartSelecting={selection.enter}
        onStopSelecting={selection.exit}
      />

      <ChapterViewControls settings={settings} />
      <fieldset disabled={settings.busy}>
        <ChapterFilterBar
          filter={list.view.filter}
          onFilterChange={list.setFilter}
          shownCount={list.shown.length}
          totalCount={all.length}
          filtered={filtered}
          onClear={list.clear}
        />
      </fieldset>

      <fieldset disabled={marking.busy}>
        {selection.active && (
          <ChapterSelectionBar
            selectedCount={selection.selected.size}
            allSelected={selection.allSelected}
            onToggleAll={selection.toggleAll}
            onBookmarks={(enabled) => {
              const ids = [...selection.selected].filter((id) => favoriteIds.has(id) !== enabled)

              marking.bookmark(ids, enabled, selection.exit)
            }}
            onMark={(read) => {
              marking.mark(selectionRequest(list.shown, selection.selected, { read }, progressById), selection.exit)
            }}
          />
        )}

        <p
          role='status'
          className={
            marking.notice === ''
              ? 'sr-only'
              : 'fixed bottom-5 left-1/2 z-50 flex -translate-x-1/2 items-center gap-3 rounded-lg border border-border bg-card px-4 py-3 text-sm shadow-lg'
          }
        >
          {marking.notice}
          {marking.undo !== null && (
            <button type='button' className='ml-3 text-primary underline' onClick={marking.undo}>
              Annuler
            </button>
          )}
          {marking.notice !== '' && (
            <button type='button' className='text-muted-foreground' onClick={marking.dismiss}>
              Fermer
            </button>
          )}
        </p>

        <AsyncRegion
          read={chapters}
          pending={<p className={NOTE_CLASS}>Chargement…</p>}
          failed={(error) => <p className='text-sm text-destructive'>Impossible de charger les chapitres : {error.message}</p>}
          isEmpty={(loaded) => loaded.length === 0}
          empty={<p className={NOTE_CLASS}>Aucun chapitre pour le moment.</p>}
        >
          {() =>
            list.shown.length === 0 ? (
              <NoMatch view={list.view} onClear={list.clear} />
            ) : (
              <ChapterRows
                novelId={novelId}
                shown={list.shown}
                marks={marks}
                numberOnly={settings.value.displayMode === 'NUMBER_ONLY'}
                selection={selection}
                onToggleRead={actions.onToggleRead}
                onToggleFavorite={actions.onToggleFavorite}
                onMarkUpTo={(chapter) => {
                  marking.mark(upToRequest(all, chapter, shownIds, progressById))
                }}
              />
            )
          }
        </AsyncRegion>
      </fieldset>
      <MarkConfirmDialog question={marking.question} onConfirm={marking.confirm} onCancel={marking.cancel} />
    </section>
  )
}
