import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { ChapterList } from '@/features/catalog/chapter-list'

const CHAPTERS = [1, 2, 3].map((id) => ({ id, novelId: 7, chapterNumber: id, title: `Chapitre ${String(id)}` }))

function renderList(onMarkBatch = vi.fn<(ids: number[], read: boolean) => Promise<void>>().mockResolvedValue(undefined)) {
  const onToggleRead = vi.fn<(chapterId: number, read: boolean) => void>()

  render(
    <MemoryRouter>
      <ChapterList
        novelId={7}
        chapters={{ data: CHAPTERS, error: null }}
        readIds={new Set([1])}
        favoriteIds={new Set()}
        onToggleRead={onToggleRead}
        onToggleFavorite={vi.fn()}
        onMarkBatch={onMarkBatch}
      />
    </MemoryRouter>,
  )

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

    expect(onMarkBatch).toHaveBeenCalledWith([2, 3], true)
    expect(await screen.findByRole('button', { name: 'Sélectionner' })).toBeInTheDocument()
  })
})
