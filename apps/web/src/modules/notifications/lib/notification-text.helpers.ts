import { formatRelativeTime } from '@/lib/dates/relative-time'
import type { NotificationResponse } from '@/lib/api/schema'
import { BADGE_MAX } from '../constants/notifications.constants'

const UNKNOWN_ACTOR = 'Quelqu’un'

/** The sentence of a notification: who, when someone acted, then what happened. */
export interface NotificationHeadline {
  actor: string | null
  action: string
}

function actorOf(notification: NotificationResponse): string {
  const pseudo = notification.actorPseudo?.trim() ?? ''

  return pseudo === '' ? UNKNOWN_ACTOR : pseudo
}

/** « Alice », « Alice et 1 autre », « Alice et 4 autres »: the latest of the readers who reacted, and how many more. */
function reactorsOf(notification: NotificationResponse): string {
  const others = notification.eventCount - 1

  if (others < 1) return actorOf(notification)

  return `${actorOf(notification)} et ${String(others)} ${others === 1 ? 'autre' : 'autres'}`
}

/**
 * What a notification says. The verbs are in the present, « vous mentionne », which agrees with everyone where the
 * past would choose a gender. A reaction and new chapters are grouped: `eventCount` says how many there are.
 */
export function headlineOf(notification: NotificationResponse): NotificationHeadline {
  switch (notification.type) {
    case 'COMMENT_REPLY':
      return { actor: actorOf(notification), action: 'a répondu à votre commentaire' }
    case 'MENTION':
      return { actor: actorOf(notification), action: 'vous mentionne' }
    case 'REACTION':
      return {
        actor: reactorsOf(notification),
        action: notification.eventCount > 1 ? 'ont réagi à votre commentaire' : 'a réagi à votre commentaire',
      }
    case 'NEW_CHAPTER':
      return {
        actor: null,
        action: notification.eventCount > 1 ? `${String(notification.eventCount)} nouveaux chapitres` : 'Nouveau chapitre',
      }
  }
}

/** « Le Roman · Chap. 12 · il y a 3 heures »: where and when, leaving out what the notification does not name. */
export function metaOf(notification: NotificationResponse, now: number = Date.now()): string {
  const chapter = notification.chapterNumber === null ? null : `Chap. ${String(notification.chapterNumber)}`

  return [notification.novelTitle, chapter, formatRelativeTime(notification.createdAt, now)]
    .filter((part) => part !== null && part !== '')
    .join(' · ')
}

/** The number the badge of the bell shows, « 9+ » past nine. */
export function badgeText(unread: number): string {
  return unread > BADGE_MAX ? `${String(BADGE_MAX)}+` : String(unread)
}

/** The name of the bell for a screen reader, which the badge alone does not tell. */
export function bellLabel(unread: number): string {
  if (unread === 0) return 'Notifications'

  return unread === 1 ? 'Notifications, 1 non lue' : `Notifications, ${String(unread)} non lues`
}
