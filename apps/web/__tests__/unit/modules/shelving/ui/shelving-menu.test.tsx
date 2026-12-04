import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ShelvingMenu } from '@/modules/shelving'
import { category, entry, novel } from '../../../../support/library-fixtures'
import { renderWithClient } from '../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../support/stub-api'

const DUNE = novel(7, 'Dune')

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('ShelvingMenu', () => {
  it('follows the novel from its panel', async () => {
    const user = userEvent.setup()
    let library: unknown[] = []
    const fetchMock = stubApi({
      'GET /api/library': () => library,
      'GET /api/categories': [],
      'POST /api/library': () => {
        library = [entry(DUNE, 'PLAN_TO_READ')]

        return library[0]
      },
    })

    renderWithClient(<ShelvingMenu novelId={DUNE.id} />)
    await user.click(screen.getByRole('button', { name: 'Ajouter à ma bibliothèque' }))
    await user.click(within(screen.getByRole('menu')).getByRole('button', { name: 'Ajouter à ma bibliothèque' }))

    expect(await screen.findByText('Dans ma bibliothèque')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'À lire' })).toHaveAttribute('aria-pressed', 'true')
    expect(writesOf(fetchMock)).toEqual([{ route: 'POST /api/library', body: { novelId: 7 } }])
  })

  it('shelves a followed novel and changes its status', async () => {
    const user = userEvent.setup()
    let shelves = [category(2, 'Classics')]
    const fetchMock = stubApi({
      'GET /api/library': [entry(DUNE, 'READING')],
      'GET /api/categories': () => shelves,
      'POST /api/categories/2/novels': () => {
        shelves = [category(2, 'Classics', [DUNE])]

        return shelves[0]
      },
      'PATCH /api/library/7': entry(DUNE, 'COMPLETED'),
    })

    renderWithClient(<ShelvingMenu novelId={DUNE.id} />)
    await user.click(await screen.findByRole('button', { name: 'Dans ma bibliothèque — gérer' }))
    await user.click(screen.getByRole('button', { name: 'Classics' }))
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Classics' })).toHaveAttribute('aria-pressed', 'true')
    })
    // The panel stays locked until the shelves are read again.
    await waitFor(() => {
      expect(screen.getByRole('menu')).not.toHaveClass('pointer-events-none')
    })
    await user.click(screen.getByRole('button', { name: 'Terminé' }))

    await waitFor(() => {
      expect(writesOf(fetchMock)).toEqual([
        { route: 'POST /api/categories/2/novels', body: { novelId: 7 } },
        { route: 'PATCH /api/library/7', body: { status: 'COMPLETED' } },
      ])
    })
  })

  it('closes on Escape', async () => {
    const user = userEvent.setup()

    stubApi({ 'GET /api/library': [], 'GET /api/categories': [] })
    renderWithClient(<ShelvingMenu novelId={DUNE.id} />)
    await user.click(screen.getByRole('button', { name: 'Ajouter à ma bibliothèque' }))
    await user.keyboard('{Escape}')

    await waitFor(() => {
      expect(screen.queryByRole('menu')).not.toBeInTheDocument()
    })
  })
})
