import { infiniteQueryOptions } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { exact, readOptions } from '@/lib/api/api.query'
import type { PageResponseNotificationResponse } from '@/lib/api/schema'
import { BELL_LIST_SIZE, INBOX_PAGE_SIZE } from '../constants/notifications.constants'

const LIST_PATH = '/api/notifications'
const UNREAD_COUNT_PATH = '/api/notifications/unread-count'

function nextPageOf(page: PageResponseNotificationResponse): number | undefined {
  return page.page + 1 < page.totalPages ? page.page + 1 : undefined
}

/** Every read of the notifications of the account: the count, the bell's list and the pages of the inbox. */
export const notificationReads = exact(LIST_PATH, UNREAD_COUNT_PATH)

/** The lists of notifications alone, whatever their page or filter. */
export const notificationLists = exact(LIST_PATH)

export const unreadCountQuery = readOptions(UNREAD_COUNT_PATH)

/** The latest notifications, read or not, which the bell's menu shows. */
export const latestNotificationsQuery = readOptions(LIST_PATH, { query: { size: BELL_LIST_SIZE } })

/** The notifications, newest first, page after page; its key extends the shape of `readOptions`. */
export const notificationPagesQuery = (unreadOnly: boolean) =>
  infiniteQueryOptions({
    queryKey: ['api', 'get', LIST_PATH, { query: { unreadOnly } }, 'pages'] as const,
    queryFn: ({ pageParam, signal }) => call('get', LIST_PATH, { query: { unreadOnly, page: pageParam, size: INBOX_PAGE_SIZE }, signal }),
    initialPageParam: 0,
    getNextPageParam: nextPageOf,
  })
