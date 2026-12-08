import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { QuoteCollection } from '@/features/account/profile-quotes'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi } from '../../../../../support/stub-api'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('QuoteCollection', () => {
  it('reads the following page and returns to the preceding quotes', async () => {
    let page = 0

    stubApi({
      'GET /api/me/quotes': () => ({
        content: [{ id: page, quotedText: page === 0 ? 'Avant' : 'Après', novelTitle: 'Roman', chapterNumber: 1, chapterTitle: 'Hiver' }],
        page,
        totalElements: 2,
        totalPages: 2,
      }),
    })
    renderWithClient(<QuoteCollection />)

    expect(await screen.findByText('Avant')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Précédent' })).toBeDisabled()
    page = 1
    await userEvent.click(screen.getByRole('button', { name: 'Suivant' }))

    expect(await screen.findByText('Après')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Suivant' })).toBeDisabled()
    page = 0
    await userEvent.click(screen.getByRole('button', { name: 'Précédent' }))

    expect(await screen.findByText('Avant')).toBeInTheDocument()
  })

  it('names an untitled chapter by its number alone', async () => {
    stubApi({
      'GET /api/me/quotes': {
        content: [{ id: 1, quotedText: 'Seul', novelTitle: 'Roman', chapterNumber: 4, chapterTitle: '' }],
        page: 0,
        totalElements: 1,
        totalPages: 1,
      },
    })
    renderWithClient(<QuoteCollection />)

    expect(await screen.findByText('Roman · Chapitre 4')).toBeInTheDocument()
  })

  it('retries a failed read and shows an empty collection', async () => {
    stubApi({})
    renderWithClient(<QuoteCollection />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Impossible de charger vos citations.')
    stubApi({ 'GET /api/me/quotes': { content: [], page: 0, totalElements: 0, totalPages: 0 } })
    await userEvent.click(screen.getByRole('button', { name: 'Réessayer' }))

    expect(await screen.findByText('Vous n’avez pas encore de citation.')).toBeInTheDocument()
  })
})
