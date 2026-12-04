import { AsyncRegion, type RegionRead } from '@/components/async-region/ui/async-region'
import type { NotificationResponse } from '@/lib/api/schema'
import { NotificationRow } from './notification-row'

const isEmpty = (notifications: NotificationResponse[]) => notifications.length === 0

interface NotificationFeedProps {
  read: RegionRead<NotificationResponse[]>
  onOpen: (notification: NotificationResponse) => void
  /** What stands in for an empty list. */
  emptyText: string
  /** The classes of the list, and of the notes that stand in for it while it loads, fails or is empty. */
  layout: { list: string; note: string }
}

/** A list of notifications with its loading, failed and empty states, as the bell's menu and the page show it. */
export function NotificationFeed({ read, onOpen, emptyText, layout }: Readonly<NotificationFeedProps>) {
  return (
    <AsyncRegion
      read={read}
      pending={<p className={layout.note}>Chargement…</p>}
      failed={() => <p className={layout.note}>Impossible de charger les notifications.</p>}
      isEmpty={isEmpty}
      empty={<p className={layout.note}>{emptyText}</p>}
    >
      {(notifications) => (
        <ul className={layout.list}>
          {notifications.map((notification) => (
            <li key={notification.id}>
              <NotificationRow notification={notification} onOpen={onOpen} />
            </li>
          ))}
        </ul>
      )}
    </AsyncRegion>
  )
}
