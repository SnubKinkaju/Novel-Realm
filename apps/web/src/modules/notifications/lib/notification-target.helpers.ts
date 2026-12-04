import type { NotificationResponse } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'

/**
 * Where a notification leads: the chapter it is about, whose reader holds its comments and passages, or the novel when
 * it names no chapter. A notification whose novel was deleted leads nowhere.
 */
export function targetOf(notification: NotificationResponse): string | null {
  if (notification.novelId === null) return null

  if (notification.chapterId === null) return paths.novel(notification.novelId)

  return paths.chapter(notification.novelId, notification.chapterId)
}
