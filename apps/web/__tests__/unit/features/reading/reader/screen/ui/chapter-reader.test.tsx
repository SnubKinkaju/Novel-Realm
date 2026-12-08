import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { NuqsTestingAdapter } from 'nuqs/adapters/testing'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ChapterReader } from '@/features/reading/reader/screen/ui/chapter-reader'
import { readOptions } from '@/lib/api/api.query'
import { sessionQuery } from '@/modules/session'
import { account } from '../../../../../../support/account-fixtures'
import { writesOf } from '../../../../../../support/stub-api'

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

const counts = readOptions('/api/notifications/unread-count')

function renderReader(
  chapterId: number,
  signedIn = false,
  readReceipt: (client: QueryClient) => Response = () => Response.json({ marked: 1, unreadCount: 3 }),
) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })

  const fetchMock = vi.fn<typeof fetch>((input, init) => {
    if (signedIn && urlOf(input).endsWith('/api/users/me')) return Promise.resolve(Response.json(account()))

    if (urlOf(input).endsWith('/api/notifications/chapters/2/read')) {
      return Promise.resolve(readReceipt(client))
    }

    return answer(input, init)
  })

  vi.stubGlobal('fetch', fetchMock)
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <NuqsTestingAdapter>
          <ChapterReader novelId={7} chapterId={chapterId} />
        </NuqsTestingAdapter>
      </MemoryRouter>
    </QueryClientProvider>,
  )

  const notificationWrites = () => writesOf(fetchMock).filter((write) => write.route.includes('/api/notifications/'))

  return { notificationWrites, client }
}

afterEach(() => {
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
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
    const { notificationWrites } = renderReader(99, true)

    expect(await screen.findByText("Ce chapitre n'existe pas.")).toBeInTheDocument()
    expect(notificationWrites()).toEqual([])
  })

  it('acknowledges only the chapter announcement once the signed-in reader sees the text', async () => {
    const visibility = vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden')
    const { notificationWrites, client } = renderReader(2, true)

    await screen.findByText('Le vent se leva.')
    expect(notificationWrites()).toEqual([])
    visibility.mockReturnValue('visible')
    fireEvent(document, new Event('visibilitychange'))

    await waitFor(() => {
      expect(notificationWrites()).toEqual([{ route: 'POST /api/notifications/chapters/2/read', body: undefined }])
      expect(client.getQueryData(counts.queryKey)).toEqual({ count: 3 })
    })
  })

  it('updates the count even when another device already acknowledged the chapter', async () => {
    const { client } = renderReader(2, true, () => Response.json({ marked: 0, unreadCount: 2 }))

    await screen.findByText('Le vent se leva.')
    await waitFor(() => {
      expect(client.getQueryData(counts.queryKey)).toEqual({ count: 2 })
    })
  })

  it('discards the count of an account that signed out during the read', async () => {
    const signOut = vi.fn((client: QueryClient) => {
      client.setQueryData(sessionQuery.queryKey, null)

      return Response.json({ marked: 1, unreadCount: 4 })
    })
    const { client } = renderReader(2, true, signOut)

    await waitFor(() => {
      expect(signOut).toHaveBeenCalledOnce()
      expect(client.isMutating()).toBe(0)
    })
    expect(client.getQueryData(counts.queryKey)).toBeUndefined()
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
