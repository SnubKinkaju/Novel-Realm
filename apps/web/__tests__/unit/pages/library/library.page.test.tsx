import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { Component as LibraryPage } from '@/pages/library/library.page'
import { category, entry, novel } from '../../../support/library-fixtures'
import { renderWithClient } from '../../../support/render-with-client'
import { stubApi, writesOf, type StubAnswers } from '../../../support/stub-api'

const DUNE = novel(1, 'Dune')
const EMMA = novel(2, 'Emma')

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubLibrary(extra: StubAnswers = {}) {
  return stubApi({
    'GET /api/library': [entry(DUNE, 'READING'), entry(EMMA, 'COMPLETED')],
    'GET /api/categories': [category(3, 'Classics', [EMMA])],
    'GET /api/progress/summary': [{ novelId: DUNE.id, totalChapters: 10, readChapters: 4 }],
    ...extra,
  })
}

describe('the library page', () => {
  it('counts the followed novels, the shelves and the chapters left to read', async () => {
    stubLibrary()
    renderWithClient(<LibraryPage />)

    expect(await screen.findByText('2 romans')).toBeInTheDocument()
    const stats = within(screen.getByRole('banner'))

    await waitFor(() => {
      expect(stats.getByText('6')).toBeInTheDocument()
    })
    expect(stats.getByText('2')).toBeInTheDocument()
    expect(stats.getByText('1')).toBeInTheDocument()
  })

  it('shows the novels of the shelf chosen in the rail', async () => {
    const user = userEvent.setup()

    stubLibrary()
    renderWithClient(<LibraryPage />)
    const rail = screen.getByRole('navigation', { name: 'Étagères' })

    await user.click(await within(rail).findByRole('button', { name: /Classics/ }))

    expect(screen.getByRole('heading', { name: 'Classics' })).toBeInTheDocument()
    expect(screen.getByText('1 roman')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Emma/ })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /Dune/ })).not.toBeInTheDocument()
  })

  it('goes back to every novel once the shelf on display is deleted', async () => {
    const user = userEvent.setup()
    const fetchMock = stubLibrary({ 'DELETE /api/categories/3': null })

    renderWithClient(<LibraryPage />)
    const rail = screen.getByRole('navigation', { name: 'Étagères' })

    await user.click(await within(rail).findByRole('button', { name: /Classics/ }))
    await user.click(screen.getByRole('button', { name: 'Supprimer' }))
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Supprimer' }))

    expect(await screen.findByRole('heading', { name: 'Tous les romans' })).toBeInTheDocument()
    expect(writesOf(fetchMock)).toEqual([{ route: 'DELETE /api/categories/3', body: undefined }])
  })
})
