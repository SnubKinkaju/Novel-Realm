import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { CreateCategoryModal, RenameCategoryModal } from '@/features/library/categories'
import { category, shelfRow, shelfSummary } from '../../../../../support/library-fixtures'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('CreateCategoryModal', () => {
  it('creates the shelf under its trimmed name, then closes', async () => {
    const user = userEvent.setup()
    const close = vi.fn()
    const fetchMock = stubApi({ 'PUT /api/categories/by-name': shelfRow(4, 'To reread'), 'GET /api/categories/summary': shelfSummary() })

    renderWithClient(<CreateCategoryModal open onClose={close} />)
    await user.type(screen.getByRole('textbox', { name: 'Nom de la nouvelle étagère' }), '  To reread ')
    await user.click(screen.getByRole('button', { name: "Créer l'étagère" }))

    await waitFor(() => {
      expect(close).toHaveBeenCalledOnce()
    })
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/categories/by-name', body: { expectedShelfVersion: 'shelves' } }])
  })

  it("shows the API's refusal and stays open", async () => {
    const user = userEvent.setup()
    const close = vi.fn()

    stubApi({
      'GET /api/categories/summary': shelfSummary(),
      'PUT /api/categories/by-name': Response.json({ code: 'STALE_SELECTION', message: 'La sélection a changé.' }, { status: 409 }),
    })
    renderWithClient(<CreateCategoryModal open onClose={close} />)
    await user.type(screen.getByRole('textbox', { name: 'Nom de la nouvelle étagère' }), 'Favourites')
    await user.click(screen.getByRole('button', { name: "Créer l'étagère" }))

    expect(await screen.findByText('La sélection a changé.')).toBeInTheDocument()
    expect(close).not.toHaveBeenCalled()
  })
})

describe('RenameCategoryModal', () => {
  it('closes without asking the API when the name stays the same', async () => {
    const user = userEvent.setup()
    const close = vi.fn()
    const fetchMock = stubApi({})

    renderWithClient(<RenameCategoryModal category={shelfRow(2, 'Classics')} open onClose={close} />)
    await user.click(screen.getByRole('button', { name: 'Renommer' }))

    expect(close).toHaveBeenCalledOnce()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('starts from the current name, focused, and sends the new one', async () => {
    const user = userEvent.setup()
    const close = vi.fn()
    const fetchMock = stubApi({ 'PATCH /api/categories/2': category(2, 'Old books'), 'GET /api/categories': [] })

    renderWithClient(<RenameCategoryModal category={shelfRow(2, 'Classics')} open onClose={close} />)
    const field = screen.getByRole('textbox', { name: "Nouveau nom de l'étagère" })

    expect(field).toHaveFocus()
    await user.clear(field)
    await user.type(field, 'Old books')
    await user.click(screen.getByRole('button', { name: 'Renommer' }))

    await waitFor(() => {
      expect(close).toHaveBeenCalledOnce()
    })
    expect(writesOf(fetchMock)).toEqual([{ route: 'PATCH /api/categories/2', body: { name: 'Old books' } }])
  })
})
