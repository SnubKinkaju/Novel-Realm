import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { NotificationInbox } from '@/features/notification/inbox'
import { notification, notificationPage } from '../../../../../support/notification-fixtures'
import { requestUrl } from '../../../../../support/review-fixtures'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

const REPLY = notification(1)
const CHAPTER = notification(2, { type: 'NEW_CHAPTER', actorPseudo: null, read: true, excerpt: null })
const ORPHAN = notification(3, { novelId: null, novelTitle: null, chapterId: null, chapterNumber: null })

afterEach(() => {
  vi.unstubAllGlobals()
})

function queryOf(input: RequestInfo | URL | undefined): URLSearchParams {
  return input === undefined ? new URLSearchParams() : requestUrl(input).searchParams
}

describe('NotificationInbox', () => {
  it('lists the notifications page after page', async () => {
    const user = userEvent.setup()
    const fetchMock = stubApi({
      'GET /api/notifications': () =>
        queryOf(fetchMock.mock.lastCall?.[0]).get('page') === '1' ? notificationPage([CHAPTER], 1, 2) : notificationPage([REPLY], 0, 2),
    })

    renderWithClient(<NotificationInbox />)
    expect(await screen.findByRole('link', { name: /Alice a répondu à votre commentaire/ })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Voir plus' }))

    expect(await screen.findByRole('link', { name: /Nouveau chapitre/ })).toHaveAttribute('href', '/novels/7/chapters/120')
    expect(screen.queryByRole('button', { name: 'Voir plus' })).not.toBeInTheDocument()
  })

  it('shows the unread notifications only', async () => {
    const user = userEvent.setup()
    const fetchMock = stubApi({ 'GET /api/notifications': notificationPage([]) })

    renderWithClient(<NotificationInbox />)
    await screen.findByText('Aucune notification pour l’instant.')
    await user.click(screen.getByRole('button', { name: 'Non lues' }))

    expect(await screen.findByText('Tout est lu.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Non lues' })).toHaveAttribute('aria-pressed', 'true')
    expect(queryOf(fetchMock.mock.lastCall?.[0]).get('unreadOnly')).toBe('true')
  })

  it('marks read a notification that leads nowhere, and all of them', async () => {
    const user = userEvent.setup()
    const fetchMock = stubApi({
      'GET /api/notifications': notificationPage([ORPHAN, CHAPTER]),
      'POST /api/notifications/3/read': null,
      'POST /api/notifications/read-all': null,
    })

    renderWithClient(<NotificationInbox />)
    await user.click(await screen.findByRole('button', { name: /Alice a répondu à votre commentaire/ }))
    await user.click(screen.getByRole('button', { name: 'Tout marquer comme lu' }))

    await waitFor(() => {
      expect(writesOf(fetchMock)).toEqual([
        { route: 'POST /api/notifications/3/read', body: undefined },
        { route: 'POST /api/notifications/read-all', body: undefined },
      ])
    })
  })
})
