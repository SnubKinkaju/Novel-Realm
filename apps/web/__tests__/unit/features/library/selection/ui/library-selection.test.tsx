import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { LibrarySelection } from '@/features/library/selection'
import { filed, novel, shelfRow } from '../../../../../support/library-fixtures'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

const items = [filed(novel(1, 'Emma'), 'PAUSED', [4]), filed(novel(2, 'Dune'))]
const shelves = [shelfRow(4, 'Voyages'), shelfRow(6, 'Favoris')]
const entries = items.map((item) => ({ novelId: item.novel.id, membershipVersion: item.membershipVersion }))

afterEach(() => vi.unstubAllGlobals())

async function chooseBoth() {
  const user = userEvent.setup()

  await user.click(screen.getByRole('button', { name: /Sélectionner les 2 résultats/ }))

  return user
}

describe('bulk library actions', () => {
  it('leaves mixed memberships untouched and sends only the changed shelves', async () => {
    const fetchMock = stubApi({ 'PUT /api/library/batch/categories': items })
    const close = vi.fn()

    renderWithClient(<LibrarySelection items={items} shelves={shelves} onClose={close} />)
    const user = await chooseBoth()

    await user.click(screen.getByRole('button', { name: 'Ranger' }))
    expect(screen.getByRole('checkbox', { name: /Voyages/ })).toBePartiallyChecked()
    await user.click(screen.getByRole('checkbox', { name: 'Favoris' }))
    await user.click(screen.getByRole('button', { name: 'Appliquer' }))
    await waitFor(() => {
      expect(close).toHaveBeenCalledOnce()
    })
    expect(writesOf(fetchMock)).toEqual([
      { route: 'PUT /api/library/batch/categories', body: { entries, presentCategoryIds: [6], absentCategoryIds: [] } },
    ])
  })
  it('sends the version displayed by the read preview only on confirmation', async () => {
    const fetchMock = stubApi({
      'POST /api/progress/novels/mark-read/preview': { unreadChapters: 7, novelCount: 2, version: 'preview' },
      'PUT /api/progress/novels/mark-read': null,
    })

    renderWithClient(<LibrarySelection items={items} shelves={shelves} onClose={vi.fn()} />)
    const user = await chooseBoth()

    await user.click(screen.getByRole('button', { name: 'Marquer les chapitres lus' }))
    const confirm = await screen.findByRole('button', { name: 'Marquer 7 chapitres lus' })

    expect(writesOf(fetchMock)).toHaveLength(1)
    await user.click(confirm)
    expect(writesOf(fetchMock).at(-1)).toEqual({
      route: 'PUT /api/progress/novels/mark-read',
      body: { novelIds: [1, 2], version: 'preview' },
    })
  })
  it('keeps the original membership version while the selection is open', async () => {
    const fetchMock = stubApi({ 'PUT /api/library/batch/removals': null })
    const close = vi.fn()
    const { rerender } = renderWithClient(<LibrarySelection items={items} shelves={shelves} onClose={close} />)
    const user = await chooseBoth()

    rerender(<LibrarySelection items={items.map((item) => ({ ...item, membershipVersion: 'new' }))} shelves={shelves} onClose={close} />)
    await user.click(screen.getByRole('button', { name: 'Retirer de la bibliothèque' }))
    await user.click(screen.getByRole('button', { name: 'Retirer 2 romans' }))
    await waitFor(() => {
      expect(close).toHaveBeenCalledOnce()
    })
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/library/batch/removals', body: { entries } }])
  })
})
