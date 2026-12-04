import { NewReleasesIcon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import type { NotificationResponse } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { headlineOf, metaOf } from '../lib/notification-text.helpers'
import { targetOf } from '../lib/notification-target.helpers'

const ROW = 'flex w-full gap-3 rounded-lg px-3 py-2.5 text-left transition-colors hover:bg-secondary'

interface NotificationRowProps {
  notification: NotificationResponse
  /** Called when the row is opened, before the link it holds is followed. */
  onOpen: (notification: NotificationResponse) => void
}

function RowPicture({ notification }: Readonly<{ notification: NotificationResponse }>) {
  if (notification.actorPseudo === null) {
    return (
      <span className='grid size-9 shrink-0 place-items-center rounded-full bg-primary/15 text-primary' aria-hidden='true'>
        <Icon icon={NewReleasesIcon} size={18} />
      </span>
    )
  }

  return <UserAvatar pseudo={notification.actorPseudo} avatarUrl={notification.actorAvatarUrl} className='size-9' />
}

function RowText({ notification }: Readonly<{ notification: NotificationResponse }>) {
  const { actor, action } = headlineOf(notification)
  const excerpt = notification.excerpt?.trim() ?? ''

  return (
    <span className='min-w-0 flex-1'>
      <span className='block text-sm leading-snug'>
        {actor !== null && <span className='font-semibold'>{actor}</span>}{' '}
        <span className={actor === null ? 'font-semibold' : 'text-muted-foreground'}>{action}</span>
      </span>
      {excerpt !== '' && <span className='mt-1 line-clamp-2 border-l-2 border-border pl-2 text-xs text-muted-foreground'>{excerpt}</span>}
      <span className='mt-1 block truncate text-xs text-muted-foreground/80'>{metaOf(notification)}</span>
    </span>
  )
}

/**
 * One notification: who acted, what they did, the excerpt quoted, then the novel, the chapter and when. An unread one
 * is tinted and dotted. Opening it follows its link to the chapter or the novel; one that leads nowhere is a button.
 */
export function NotificationRow({ notification, onOpen }: Readonly<NotificationRowProps>) {
  const target = targetOf(notification)
  const className = cn(ROW, !notification.read && 'bg-primary/5')
  const open = () => {
    onOpen(notification)
  }

  const content = (
    <>
      <RowPicture notification={notification} />
      <RowText notification={notification} />
      {!notification.read && (
        <span className='mt-1.5 size-2 shrink-0 rounded-full bg-primary'>
          <span className='sr-only'>Non lue</span>
        </span>
      )}
    </>
  )

  if (target === null) {
    return (
      <button type='button' onClick={open} className={className}>
        {content}
      </button>
    )
  }

  return (
    <Link to={target} onClick={open} className={className}>
      {content}
    </Link>
  )
}
