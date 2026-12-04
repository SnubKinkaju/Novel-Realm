import { Loading03Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { cn } from '@/lib/styling/class-names'
import { NotificationFeed, useMarkAllNotificationsRead, useReadOnOpen } from '@/modules/notifications'
import { useNotificationInbox } from '../hooks/use-notification-inbox'

const INBOX_LAYOUT = {
  list: 'space-y-1 rounded-xl border border-border bg-card p-1.5',
  note: 'py-16 text-center text-sm text-muted-foreground',
}

function FilterPill({ label, selected, onSelect }: Readonly<{ label: string; selected: boolean; onSelect: () => void }>) {
  return (
    <button
      type='button'
      aria-pressed={selected}
      onClick={onSelect}
      className={cn(
        'rounded-full px-4 py-1.5 text-sm font-semibold transition-colors',
        selected ? 'bg-primary text-primary-foreground' : 'bg-secondary text-muted-foreground hover:text-foreground',
      )}
    >
      {label}
    </button>
  )
}

/**
 * The page of the notifications: all of them or the unread ones, newest first, page after page. Opening one marks it
 * read and leads to its chapter or its novel.
 */
export function NotificationInbox() {
  const inbox = useNotificationInbox()
  const markAllRead = useMarkAllNotificationsRead()
  const readOnOpen = useReadOnOpen()
  const anyUnread = inbox.notifications?.some((notification) => !notification.read) ?? false

  return (
    <div className='mx-auto max-w-3xl px-6 py-10'>
      <header className='mb-6 flex flex-wrap items-end justify-between gap-3'>
        <div>
          <h1 className='text-2xl font-bold tracking-tight'>Notifications</h1>
          <p className='mt-1 text-sm text-muted-foreground'>
            Les réponses, les mentions, les réactions et les nouveaux chapitres de vos romans.
          </p>
        </div>
        {anyUnread && (
          <Button
            variant='outline'
            size='sm'
            disabled={markAllRead.isPending}
            onClick={() => {
              markAllRead.mutate()
            }}
          >
            Tout marquer comme lu
          </Button>
        )}
      </header>

      <div className='mb-4 flex gap-2'>
        <FilterPill
          label='Toutes'
          selected={!inbox.unreadOnly}
          onSelect={() => {
            inbox.setUnreadOnly(false)
          }}
        />
        <FilterPill
          label='Non lues'
          selected={inbox.unreadOnly}
          onSelect={() => {
            inbox.setUnreadOnly(true)
          }}
        />
      </div>

      <NotificationFeed
        read={{ data: inbox.notifications, error: inbox.error }}
        onOpen={readOnOpen}
        emptyText={inbox.unreadOnly ? 'Tout est lu.' : 'Aucune notification pour l’instant.'}
        layout={INBOX_LAYOUT}
      />

      {inbox.hasMore && (
        <div className='mt-6 flex justify-center'>
          <Button variant='outline' className='rounded-full' disabled={inbox.loadingMore} onClick={inbox.loadMore}>
            {inbox.loadingMore && <Icon icon={Loading03Icon} size={16} className='animate-spin' />}
            {inbox.loadingMore ? 'Chargement…' : 'Voir plus'}
          </Button>
        </div>
      )}
    </div>
  )
}
