import { QueryClientProvider, type QueryClient } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { NuqsTestingAdapter } from 'nuqs/adapters/testing'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ProfileScreen } from '@/features/account/profile/ui/profile-screen'
import type { UserResponse } from '@/lib/api/schema'
import { sessionQuery } from '@/modules/session'
import { account } from '../../../../../support/account-fixtures'
import { testQueryClient } from '../../../../../support/render-with-client'
import { stubApi } from '../../../../../support/stub-api'

const STATS = {
  chaptersRead: 3,
  novelsFollowed: 1,
  novelsCompleted: 0,
  chaptersFavorited: 0,
  readingDays: 2,
  currentStreak: 1,
  longestStreak: 2,
}

function renderProfile(user: UserResponse | null, searchParams = ''): QueryClient {
  const client = testQueryClient()

  client.setQueryData(sessionQuery.queryKey, user)
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <NuqsTestingAdapter searchParams={searchParams}>
          <ProfileScreen />
        </NuqsTestingAdapter>
      </MemoryRouter>
    </QueryClientProvider>,
  )

  return client
}

afterEach(() => {
  vi.unstubAllGlobals()
  localStorage.clear()
})

describe('ProfileScreen', () => {
  it('shows the identity, the statistics and the Profile tab', async () => {
    stubApi({ 'GET /api/users/me/stats': STATS })
    renderProfile(account({ pseudo: 'lectrice' }))

    expect(screen.getByRole('heading', { name: 'lectrice' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Profil' })).toHaveAttribute('aria-selected', 'true')
    expect(screen.getByLabelText('Pseudo')).toHaveValue('lectrice')
    expect(await screen.findByText('Chapitres lus')).toBeInTheDocument()
  })

  it('opens the tab the URL names, and another on a click', async () => {
    stubApi({ 'GET /api/users/me/stats': STATS })
    renderProfile(account({ provider: 'GOOGLE' }), '?tab=apparence')

    expect(screen.getByRole('heading', { name: "Couleur d'accent" })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('tab', { name: 'Compte' }))

    expect(screen.getByRole('tab', { name: 'Compte' })).toHaveAttribute('aria-selected', 'true')
    expect(screen.getByText(/votre mot de passe se gère directement depuis votre compte Google/)).toBeInTheDocument()
  })

  it('says when the statistics cannot be read', async () => {
    stubApi({})
    renderProfile(account())

    expect(await screen.findByText('Statistiques indisponibles pour le moment.')).toBeInTheDocument()
  })

  it('displays the frozen quote with paragraph breaks in the profile', async () => {
    const text = 'Derniers mots.\n\nTout un paragraphe.\n\nPuis'

    stubApi({
      'GET /api/users/me/stats': STATS,
      'GET /api/me/quotes': {
        content: [{ id: 8, quotedText: text, novelTitle: 'Les îles', chapterNumber: 3, chapterTitle: 'Lever du jour' }],
        page: 0,
        totalElements: 1,
        totalPages: 1,
      },
    })
    renderProfile(account(), '?tab=citations')

    const quote = await screen.findByRole('blockquote')

    expect(quote.textContent).toBe(text)
    expect(quote).toHaveClass('whitespace-pre-wrap')
    expect(screen.getByText('Les îles · Chapitre 3 · Lever du jour')).toBeInTheDocument()
  })

  it('renders nothing once signed out', () => {
    stubApi({})
    renderProfile(null)

    expect(screen.queryByRole('tablist')).not.toBeInTheDocument()
  })
})
