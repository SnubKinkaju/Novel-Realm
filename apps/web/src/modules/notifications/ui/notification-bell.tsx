import { Notification03Icon } from '@hugeicons/core-free-icons'
import { useQuery } from '@tanstack/react-query'
import { useCallback, useRef, useState } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { useDismiss } from '@/hooks/use-dismiss'
import type { UnreadCountResponse } from '@/lib/api/schema'
import { useNotificationStream } from '../hooks/use-notification-stream'
import { unreadCountQuery } from '../hooks/notifications.queries'
import { badgeText, bellLabel } from '../lib/notification-text.helpers'
import { NotificationMenu } from './notification-menu'

const countOf = (answer: UnreadCountResponse) => answer.count

/**
 * The bell of the bar, for a signed-in account: its badge counts the unread notifications, and it drops the menu of the
 * latest ones. While it is shown, the stream of the API keeps the count and the lists live.
 */
export function NotificationBell() {
  const unread = useQuery({ ...unreadCountQuery, select: countOf }).data ?? 0
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null)
  const close = useCallback(() => {
    setOpen(false)
  }, [])

  useNotificationStream()
  useDismiss(container, open, close)

  return (
    <div ref={container} className='relative'>
      <button
        type='button'
        onClick={() => {
          setOpen((wasOpen) => !wasOpen)
        }}
        aria-label={bellLabel(unread)}
        aria-expanded={open}
        className='relative grid size-9 place-items-center rounded-full text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
      >
        <Icon icon={Notification03Icon} size={20} />
        {unread > 0 && (
          <span
            aria-hidden='true'
            className='absolute -right-0.5 -top-0.5 grid h-4 min-w-4 place-items-center rounded-full bg-primary px-1 text-[10px] font-bold leading-none text-primary-foreground tabular-nums'
          >
            {badgeText(unread)}
          </span>
        )}
      </button>

      {open && <NotificationMenu unread={unread} onClose={close} />}
    </div>
  )
}
