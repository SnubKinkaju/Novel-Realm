import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import type { NotificationResponse, PageResponseNotificationResponse } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'
import { useMarkAllNotificationsRead, useReadOnOpen } from '../hooks/notifications.mutations'
import { latestNotificationsQuery } from '../hooks/notifications.queries'
import { NotificationFeed } from './notification-feed'

const MENU_LAYOUT = { list: '', note: 'px-3 py-6 text-center text-sm text-muted-foreground' }

const contentOf = (page: PageResponseNotificationResponse) => page.content

interface NotificationMenuProps {
  unread: number
  onClose: () => void
}

/** The menu the bell drops: the latest notifications, marking them all read, and the way to the page of them all. */
export function NotificationMenu({ unread, onClose }: Readonly<NotificationMenuProps>) {
  const latest = useQuery({ ...latestNotificationsQuery, select: contentOf })
  const markAllRead = useMarkAllNotificationsRead()
  const readOnOpen = useReadOnOpen()
  const open = (notification: NotificationResponse) => {
    readOnOpen(notification)
    onClose()
  }

  return (
    <div
      role='dialog'
      aria-label='Notifications'
      className='absolute right-0 top-12 z-50 w-[min(24rem,calc(100vw-2rem))] overflow-hidden rounded-xl border border-border bg-popover shadow-2xl shadow-background/50'
    >
      <div className='flex items-center justify-between border-b border-border px-4 py-3'>
        <p className='font-heading text-sm font-bold'>Notifications</p>
        {unread > 0 && (
          <button
            type='button'
            onClick={() => {
              markAllRead.mutate()
            }}
            disabled={markAllRead.isPending}
            className='text-xs font-semibold text-primary transition-colors hover:text-primary-active disabled:opacity-60'
          >
            Tout marquer comme lu
          </button>
        )}
      </div>

      <div className='max-h-[min(28rem,70vh)] overflow-y-auto p-1.5'>
        <NotificationFeed read={latest} onOpen={open} emptyText='Aucune notification pour l’instant.' layout={MENU_LAYOUT} />
      </div>

      <Link
        to={paths.notifications}
        onClick={onClose}
        className='block border-t border-border px-4 py-2.5 text-center text-sm font-semibold text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
      >
        Voir toutes les notifications
      </Link>
    </div>
  )
}
