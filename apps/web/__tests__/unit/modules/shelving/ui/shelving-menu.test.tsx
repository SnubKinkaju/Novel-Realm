import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ShelvingMenu } from '@/modules/shelving'
import { filed, novel, shelfRow, shelfSummary } from '../../../../support/library-fixtures'
import { renderWithClient } from '../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../support/stub-api'

const book = novel(7, 'Dune')
const item = filed(book, 'PAUSED')
const summary = shelfSummary([shelfRow(2, 'Classics')])

afterEach(() => vi.unstubAllGlobals())
describe('ShelvingMenu', () => {
  it('adds in one tap without sending a status', async () => {
    const fetchMock = stubApi({ 'GET /api/library': [], 'PUT /api/library/7': filed(book), 'GET /api/categories/summary': summary })

    renderWithClient(<ShelvingMenu novelId={7} />)
    await userEvent.click(screen.getByRole('button', { name: 'Ajouter à ma bibliothèque' }))
    expect(await screen.findByText(/Sans étagère · Ranger/)).toBeInTheDocument()
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/library/7', body: {} }])
  })
  it('reads back a committed follow after a lost response', async () => {
    const fetchMock = stubApi({
      'GET /api/library': [],
      'GET /api/categories/summary': summary,
      'GET /api/library/7': filed(book),
      'PUT /api/library/7': () => {
        throw new TypeError('Connection closed')
      },
    })

    renderWithClient(<ShelvingMenu novelId={7} />)
    await userEvent.click(screen.getByRole('button', { name: 'Ajouter à ma bibliothèque' }))
    expect(await screen.findByText(/Sans étagère · Ranger/)).toBeInTheDocument()
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/library/7', body: {} }])
  })

  it('discards a new shelf name when the account asks where to file a new novel', async () => {
    const user = userEvent.setup()
    const fetchMock = stubApi({
      'GET /api/library': [],
      'GET /api/categories/summary': summary,
      'PUT /api/library/7': Response.json({ code: 'CATEGORY_SELECTION_REQUIRED', message: 'Choisissez les étagères.' }, { status: 409 }),
    })

    renderWithClient(<ShelvingMenu novelId={7} />)
    await user.click(screen.getByRole('button', { name: 'Ajouter à ma bibliothèque' }))
    const picker = await screen.findByRole('dialog')

    await user.click(within(picker).getByRole('button', { name: 'Nouvelle étagère' }))
    await user.type(within(picker).getByRole('textbox'), 'Voyages{Enter}')
    expect(within(picker).getByRole('checkbox', { name: 'Voyages' })).toBeChecked()
    await user.click(within(picker).getByRole('button', { name: 'Annuler' }))
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/library/7', body: {} }])
  })

  it('files the checked shelf after confirmation', async () => {
    const fetchMock = stubApi({
      'GET /api/library': [item],
      'GET /api/library/7': item,
      'GET /api/categories/summary': summary,
      'PUT /api/library/7/categories': filed(book, 'PAUSED', [2]),
    })

    renderWithClient(<ShelvingMenu novelId={7} />)
    await userEvent.click(await screen.findByRole('button', { name: 'Ranger' }))
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Classics' }))
    expect(writesOf(fetchMock)).toEqual([])
    await userEvent.click(screen.getByRole('button', { name: 'Appliquer' }))
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    })
    expect(writesOf(fetchMock)[0]?.route).toBe('PUT /api/library/7/categories')
  })
  it('dismisses the form without changing the saved status', async () => {
    const fetchMock = stubApi({ 'GET /api/library': [item], 'GET /api/library/7': item, 'GET /api/categories/summary': summary })

    renderWithClient(<ShelvingMenu novelId={7} />)
    await userEvent.click(await screen.findByRole('button', { name: 'Ranger' }))
    const dialog = await screen.findByRole('dialog')

    expect(within(dialog).getByRole('button', { name: 'En pause' })).toHaveAttribute('aria-pressed', 'true')
    await userEvent.keyboard('{Escape}')
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    })
    expect(writesOf(fetchMock)).toEqual([])
  })
})
