import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ReadingHistory } from '@/features/reading/history/ui/reading-history'

const ENTRY = {
  chapterId: 31,
  chapterNumber: 3,
  chapterTitle: 'La tempête',
  novelId: 7,
  novelTitle: 'Les Marées',
  novelCoverImageUrl: null,
  read: false,
  scrollPosition: 42,
  readAt: '2026-11-01T10:00:00Z',
}

function pageOf(entries: (typeof ENTRY)[]) {
  return { content: entries, page: 0, size: 15, totalElements: entries.length, totalPages: 1 }
}

function renderHistory() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })

  render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <ReadingHistory />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('ReadingHistory', () => {
  it('lists the chapters opened, with a way back into each', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>(() => Promise.resolve(Response.json(pageOf([ENTRY])))),
    )
    renderHistory()

    expect(await screen.findByText('Ch. 3 — La tempête')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Reprendre' })).toHaveAttribute('href', '/novels/7/chapters/31')
    expect(screen.getByText('à 42%')).toBeInTheDocument()
  })

  it('clears the whole history once confirmed, then shows it empty', async () => {
    let cleared = false

    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>((_input, init) => {
        if (init?.method === 'DELETE') {
          cleared = true

          return Promise.resolve(new Response(null, { status: 204 }))
        }

        return Promise.resolve(Response.json(pageOf(cleared ? [] : [ENTRY])))
      }),
    )
    renderHistory()

    await userEvent.click(await screen.findByRole('button', { name: 'Tout vider' }))
    await userEvent.click(screen.getByRole('button', { name: 'Supprimer' }))

    expect(await screen.findByText('Votre historique est vide. Ouvrez un chapitre pour le remplir.')).toBeInTheDocument()
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    })
  })

  it('says why the history cannot be read', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>(() => Promise.resolve(Response.json({ message: 'Service indisponible' }, { status: 503 }))),
    )
    renderHistory()

    expect(await screen.findByText("Impossible de charger l'historique : Service indisponible")).toBeInTheDocument()
  })
})
