import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ChapterReader } from '@/features/reading/reader/screen/ui/chapter-reader'

const CHAPTER = {
  id: 2,
  novelId: 7,
  chapterNumber: 2,
  title: 'La traversée',
  content: 'Le vent se leva.\n\nLa mer gronda.',
  createdAt: '2026-11-01T10:00:00Z',
}

const CHAPTERS = [1, 2, 3].map((id) => ({ id, novelId: 7, chapterNumber: id, title: `Chapitre ${String(id)}` }))

const urlOf = (input: RequestInfo | URL): string => (input instanceof Request ? input.url : input.toString())

function answer(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const url = urlOf(input)

  if (init?.method === 'PUT') {
    return Promise.resolve(Response.json({ chapterId: 2, read: true, scrollPosition: 100, readAt: CHAPTER.createdAt }))
  }

  if (url.endsWith('/api/chapters/2')) {
    return Promise.resolve(Response.json(CHAPTER))
  }

  if (url.endsWith('/api/chapters/novel/7')) {
    return Promise.resolve(Response.json(CHAPTERS))
  }

  if (url.endsWith('/api/novels/7')) {
    return Promise.resolve(Response.json({ id: 7, title: 'Les Marées' }))
  }

  if (url.endsWith('/api/progress/novels/7')) {
    return Promise.resolve(Response.json([]))
  }

  return Promise.resolve(Response.json({ message: 'Chapitre introuvable' }, { status: 404 }))
}

function renderReader(chapterId: number) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })

  vi.stubGlobal('fetch', vi.fn<typeof fetch>(answer))
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <ChapterReader novelId={7} chapterId={chapterId} />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

afterEach(() => {
  vi.unstubAllGlobals()
  localStorage.clear()
})

describe('ChapterReader', () => {
  it('shows the chapter in paragraphs, under the novel title, with its neighbours', async () => {
    renderReader(2)

    expect(await screen.findByRole('heading', { name: 'La traversée' })).toBeInTheDocument()
    expect(screen.getByText('Le vent se leva.')).toBeInTheDocument()
    expect(screen.getByText('La mer gronda.')).toBeInTheDocument()
    expect(await screen.findByText('Les Marées')).toBeInTheDocument()
    expect(await screen.findByRole('link', { name: /Suivant/ })).toHaveAttribute('href', '/novels/7/chapters/3')
    expect(screen.getByRole('link', { name: /Précédent/ })).toHaveAttribute('href', '/novels/7/chapters/1')
  })

  it('marks the chapter read from the header', async () => {
    renderReader(2)

    await userEvent.click(await screen.findByRole('button', { name: 'Marquer comme lu' }))

    expect(await screen.findByRole('button', { name: 'Marqué comme lu' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('says when the chapter does not exist', async () => {
    renderReader(99)

    expect(await screen.findByText("Ce chapitre n'existe pas.")).toBeInTheDocument()
  })

  it('applies a theme chosen in the settings panel to the page', async () => {
    renderReader(2)

    await userEvent.click(within(await screen.findByRole('banner')).getByRole('button', { name: 'Réglages de lecture' }))
    await userEvent.click(screen.getByRole('button', { name: /Sépia/ }))

    await waitFor(() => {
      expect(JSON.parse(localStorage.getItem('reader-prefs') ?? '{}')).toMatchObject({ themeId: 'sepia' })
    })
    expect(screen.getByRole('button', { name: /Sépia/ })).toHaveAttribute('aria-pressed', 'true')
  })
})
