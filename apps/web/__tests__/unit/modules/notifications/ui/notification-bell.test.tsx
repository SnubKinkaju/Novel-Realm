import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { NotificationBell } from '@/modules/notifications'
import { openSources, stubEventSource } from '../../../../support/fake-event-source'
import { notification, notificationPage } from '../../../../support/notification-fixtures'
import { requestUrl } from '../../../../support/review-fixtures'
import { renderWithClient } from '../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../support/stub-api'

const REPLY = notification(1)
const MENTION = notification(2, { type: 'MENTION', actorPseudo: 'Bruno', read: true })

afterEach(() => {
  vi.unstubAllGlobals()
})

function countReads(fetchMock: ReturnType<typeof stubApi>): number {
  return fetchMock.mock.calls.filter(([input]) => requestUrl(input).pathname === '/api/notifications/unread-count').length
}

describe('NotificationBell', () => {
  it('counts the unread notifications, and follows the count the stream sends', async () => {
    const sources = stubEventSource()

    stubApi({ 'GET /api/notifications/unread-count': { count: 2 } })
    renderWithClient(<NotificationBell />)

    expect(await screen.findByRole('button', { name: 'Notifications, 2 non lues' })).toHaveTextContent('2')

    act(() => {
      sources[0]?.emit('notification', { seq: 5, unreadCount: 12 })
    })

    expect(await screen.findByRole('button', { name: 'Notifications, 12 non lues' })).toHaveTextContent('9+')
  })

  it('reads the count again when the stream comes back after a cut', async () => {
    const sources = stubEventSource()
    const fetchMock = stubApi({ 'GET /api/notifications/unread-count': { count: 0 } })

    renderWithClient(<NotificationBell />)
    await screen.findByRole('button', { name: 'Notifications' })
    act(() => {
      sources[0]?.open()
      sources[0]?.open()
    })

    await waitFor(() => {
      expect(countReads(fetchMock)).toBe(2)
    })
  })

  it('lists the latest notifications and marks one read as it opens', async () => {
    const user = userEvent.setup()

    stubEventSource()
    const fetchMock = stubApi({
      'GET /api/notifications/unread-count': { count: 1 },
      'GET /api/notifications': notificationPage([REPLY, MENTION]),
      'POST /api/notifications/1/read': null,
      'POST /api/notifications/2/read': null,
    })

    renderWithClient(<NotificationBell />)
    await user.click(await screen.findByRole('button', { name: 'Notifications, 1 non lue' }))
    const menu = screen.getByRole('dialog', { name: 'Notifications' })
    const reply = await within(menu).findByRole('link', { name: /Alice a répondu à votre commentaire/ })

    expect(reply).toHaveAttribute('href', '/novels/7/chapters/120')
    expect(within(menu).getByRole('link', { name: /Bruno vous mentionne/ })).toBeInTheDocument()
    expect(within(menu).getByRole('link', { name: 'Voir toutes les notifications' })).toHaveAttribute('href', '/notifications')

    await user.click(reply)

    await waitFor(() => {
      expect(writesOf(fetchMock)).toEqual([{ route: 'POST /api/notifications/1/read', body: undefined }])
    })
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })

  it('marks every notification read', async () => {
    const user = userEvent.setup()
    let unread = 2

    stubEventSource()
    const fetchMock = stubApi({
      'GET /api/notifications/unread-count': () => ({ count: unread }),
      'GET /api/notifications': notificationPage([REPLY]),
      'POST /api/notifications/read-all': () => {
        unread = 0

        return null
      },
    })

    renderWithClient(<NotificationBell />)
    await user.click(await screen.findByRole('button', { name: 'Notifications, 2 non lues' }))
    await user.click(screen.getByRole('button', { name: 'Tout marquer comme lu' }))

    expect(await screen.findByRole('button', { name: 'Notifications' })).not.toHaveTextContent(/\d/)
    expect(writesOf(fetchMock)).toEqual([{ route: 'POST /api/notifications/read-all', body: undefined }])
    expect(screen.queryByRole('button', { name: 'Tout marquer comme lu' })).not.toBeInTheDocument()
  })

  it('says when there is nothing to show', async () => {
    const user = userEvent.setup()

    stubEventSource()
    stubApi({ 'GET /api/notifications/unread-count': { count: 0 }, 'GET /api/notifications': notificationPage([]) })

    renderWithClient(<NotificationBell />)
    await user.click(await screen.findByRole('button', { name: 'Notifications' }))

    expect(await screen.findByText('Aucune notification pour l’instant.')).toBeInTheDocument()
  })

  it('closes its stream when it leaves', async () => {
    stubEventSource()
    stubApi({ 'GET /api/notifications/unread-count': { count: 0 } })

    const { unmount } = renderWithClient(<NotificationBell />)

    await screen.findByRole('button', { name: 'Notifications' })
    expect(openSources()).toHaveLength(1)

    unmount()

    expect(openSources()).toEqual([])
  })
})
