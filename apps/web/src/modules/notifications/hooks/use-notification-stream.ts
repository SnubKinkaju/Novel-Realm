import { useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import { holdNotificationStream } from '../lib/notification-stream.service'
import { notificationLists, notificationReads, unreadCountQuery } from './notifications.queries'

/**
 * Keeps the notifications of the signed-in account live while the caller is mounted: each event of the API's stream
 * sets the unread count it carries and marks the lists stale; a reconnection reads everything again, since the events
 * sent during the cut are lost. Mount it only for a signed-in account.
 */
export function useNotificationStream(): void {
  const client = useQueryClient()

  useEffect(() => {
    const refreshAll = () => {
      void client.invalidateQueries(notificationReads)
    }

    return holdNotificationStream({
      onSignal: (signal) => {
        if (signal === null) {
          refreshAll()

          return
        }

        client.setQueryData(unreadCountQuery.queryKey, { count: signal.unreadCount })
        void client.invalidateQueries(notificationLists)
      },
      onReconnect: refreshAll,
    })
  }, [client])
}
