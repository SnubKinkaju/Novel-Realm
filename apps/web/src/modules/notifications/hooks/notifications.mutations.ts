import { useMutation, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import type { NotificationResponse } from '@/lib/api/schema'
import { sessionQuery } from '@/modules/session'
import { notificationReads, unreadCountQuery } from './notifications.queries'

function useMarkNotificationRead() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: (id: number) => call('post', '/api/notifications/{id}/read', { path: { id } }),
    onSuccess: () => client.invalidateQueries(notificationReads),
  })
}

/**
 * What opening a notification does: it marks the notification read when it was not, then reads the count and the
 * lists again. The write outlives the menu or the page the notification was opened from.
 */
export function useReadOnOpen(): (notification: NotificationResponse) => void {
  const markRead = useMarkNotificationRead()

  return (notification) => {
    if (!notification.read) markRead.mutate(notification.id)
  }
}

export function useMarkAllNotificationsRead() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: () => call('post', '/api/notifications/read-all'),
    onSuccess: () => client.invalidateQueries(notificationReads),
  })
}

export function useMarkChapterNotificationsRead() {
  const client = useQueryClient()

  return useMutation({
    mutationFn: ({ chapterId }: { chapterId: number; userId: number }) =>
      call('post', '/api/notifications/chapters/{chapterId}/read', { path: { chapterId } }),
    onSuccess: (result, { userId }) => {
      if (client.getQueryData(sessionQuery.queryKey)?.id !== userId) return

      const previous = client.getQueryData(unreadCountQuery.queryKey)

      client.setQueryData(unreadCountQuery.queryKey, { count: result.unreadCount })

      if (result.marked > 0 || previous?.count !== result.unreadCount) {
        void client.invalidateQueries(notificationReads)
      }
    },
  })
}
