import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import type { ChapterViewRequest } from '@/lib/api/schema'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { ChapterList } from '@/features/catalog/chapter-list'

const CHAPTERS = [1, 2, 3].map((id) => ({
  id,
  novelId: 7,
  chapterNumber: id,
  createdAt: '2026-01-01T00:00:00Z',
  title: `Chapitre ${String(id)}`,
}))

/** Chapter 1 is read, chapter 2 begun at 42 %, chapter 3 untouched; chapter 3 is a favourite. */
const PROGRESS = new Map([
  [1, { read: true, scrollPosition: 100 }],
  [2, { read: false, scrollPosition: 42 }],
])

function renderList(
  onMarkBatch = vi
    .fn<(ids: number[], enabled: boolean, bookmark?: boolean) => Promise<number[]>>()
    .mockImplementation((ids) => Promise.resolve(ids)),
) {
  const onToggleRead = vi.fn<(chapterId: number, read: boolean) => void>()

  function List() {
    const [value, setValue] = useState<ChapterViewRequest>({
      readFilter: 'ALL',
      bookmarkedOnly: false,
      sortDirection: 'ASC',
      sortBy: 'NUMBER',
      displayMode: 'TITLE_AND_NUMBER',
    })
    const settings = {
      value,
      account: false,
      customView: false,
      setAccount: vi.fn(),
      change: (patch: Partial<ChapterViewRequest>) => {
        setValue({ ...value, ...patch })
      },
      busy: false,
      error: false,
      reset: vi.fn(),
      retry: vi.fn(),
    }

    return (
      <MemoryRouter>
        <ChapterList
          novelId={7}
          chapters={{ data: CHAPTERS, error: null }}
          progressById={PROGRESS}
          favoriteIds={new Set([3])}
          onToggleRead={onToggleRead}
          onToggleFavorite={vi.fn()}
          onMarkBatch={({ ids, enabled, bookmark }, feedback) => {
            void onMarkBatch(ids, enabled, bookmark).then(feedback.onSuccess, feedback.onError)
          }}
          settings={settings}
        />
      </MemoryRouter>
    )
  }

  render(<List />)

  return { onMarkBatch, onToggleRead }
}

describe('ChapterList', () => {
  it('links each chapter to the reader and marks one read in place', async () => {
    const { onToggleRead } = renderList()

    expect(screen.getByRole('link', { name: /Chapitre 2/ })).toHaveAttribute('href', '/novels/7/chapters/2')

    await userEvent.click(screen.getAllByRole('button', { name: 'Marquer lu' })[0] as HTMLElement)

    expect(onToggleRead).toHaveBeenCalledWith(2, true)
  })

  it('says when no chapter matches the search', async () => {
    renderList()

    await userEvent.type(screen.getByRole('searchbox', { name: 'Rechercher un chapitre' }), 'dragon')

    expect(screen.getByText('Aucun chapitre ne correspond à « dragon ».')).toBeInTheDocument()
  })

  it('marks every chapter from one onwards, then leaves the selection mode', async () => {
    const { onMarkBatch } = renderList()

    await userEvent.click(screen.getByRole('button', { name: 'Sélectionner' }))
    await userEvent.click(screen.getAllByRole('button', { name: "Sélectionner à partir d'ici" })[1] as HTMLElement)
    await userEvent.click(screen.getByRole('button', { name: 'Marquer lu' }))

    expect(onMarkBatch).toHaveBeenCalledWith([2, 3], true, false)
    expect(await screen.findByRole('button', { name: 'Sélectionner' })).toBeInTheDocument()
  })

  it('shows where the reader stands in a chapter begun and not finished', () => {
    renderList()

    expect(screen.getByRole('link', { name: /Chapitre 2/ })).toHaveTextContent('En cours · 42 %')
    expect(screen.getByRole('link', { name: /Chapitre 3/ })).not.toHaveTextContent('En cours')
  })

  it('filters on the read state and the favourites, counts what shows, and clears the filters', async () => {
    renderList()

    await userEvent.click(screen.getByRole('button', { name: 'Non lus' }))

    expect(screen.queryByRole('link', { name: /Chapitre 1/ })).not.toBeInTheDocument()
    expect(screen.getByText('2 affichés sur 3')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Favoris' }))
    await userEvent.click(screen.getByRole('button', { name: 'En cours' }))

    expect(screen.getByText('Aucun chapitre ne correspond à ces filtres.')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Réinitialiser les filtres' }))

    expect(screen.getAllByRole('link')).toHaveLength(3)
  })

  it('marks read up to a chapter included, only the chapters not read yet, and says how many', async () => {
    const { onMarkBatch } = renderList()

    await userEvent.click(screen.getByRole('button', { name: "Marquer lus jusqu'au chapitre 3 inclus" }))

    expect(onMarkBatch).toHaveBeenCalledWith([2, 3], true, false)
    expect(await screen.findByText('2 chapitres marqués lus')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Annuler' }))
    expect(onMarkBatch).toHaveBeenLastCalledWith([2, 3], false, false)
  })

  it('asks first when the filters hide chapters that marking up to one would reach', async () => {
    const { onMarkBatch } = renderList()

    await userEvent.type(screen.getByRole('searchbox', { name: 'Rechercher un chapitre' }), '3')
    await userEvent.click(screen.getByRole('button', { name: "Marquer lus jusqu'au chapitre 3 inclus" }))

    expect(screen.getByRole('dialog')).toHaveTextContent(
      "Marquer comme lus les 2 chapitres jusqu'au chapitre 3 inclus ? L'un d'eux est masqué par les filtres.",
    )
    expect(onMarkBatch).not.toHaveBeenCalled()

    await userEvent.click(screen.getByRole('button', { name: 'Annuler' }))
    await userEvent.click(screen.getByRole('button', { name: "Marquer lus jusqu'au chapitre 3 inclus" }))
    await userEvent.click(screen.getByRole('button', { name: 'Confirmer' }))

    expect(onMarkBatch).toHaveBeenCalledWith([2, 3], true, false)
  })

  it('undoes only the bookmarks the server actually changed', async () => {
    const { onMarkBatch } = renderList()

    onMarkBatch.mockResolvedValueOnce([2])

    await userEvent.click(screen.getByRole('button', { name: 'Sélectionner' }))
    await userEvent.click(screen.getByRole('button', { name: 'Tout sélectionner' }))
    await userEvent.click(screen.getByRole('button', { name: 'Ajouter les signets' }))

    expect(await screen.findByText('1 signet ajouté')).toBeInTheDocument()
    expect(onMarkBatch).toHaveBeenCalledWith([1, 2], true, true)

    await userEvent.click(screen.getByRole('button', { name: 'Annuler' }))
    expect(onMarkBatch).toHaveBeenLastCalledWith([2], false, true)
  })

  it('names the chapter the server refused and keeps the selection for another try', async () => {
    renderList(vi.fn<(ids: number[], read: boolean) => Promise<number[]>>().mockRejectedValue(new Error('offline')))

    await userEvent.click(screen.getByRole('button', { name: 'Sélectionner' }))
    await userEvent.click(screen.getByRole('button', { name: /Chapitre 1/ }))
    await userEvent.click(screen.getByRole('button', { name: 'Marquer non lu' }))

    expect(await screen.findByText("Le chapitre 1 n'a pas pu être marqué non lu. Réessayez.")).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Annuler' })).toBeInTheDocument()
  })
})
