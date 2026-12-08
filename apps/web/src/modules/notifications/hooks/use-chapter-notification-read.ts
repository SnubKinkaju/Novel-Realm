import { useEffect } from 'react'
import { useSession } from '@/modules/session'
import { useMarkChapterNotificationsRead } from './notifications.mutations'

/** A chapter opened in a background tab counts once its text is on screen. */
export function useChapterNotificationRead(chapterId: number): void {
  const userId = useSession()?.id
  const { mutate } = useMarkChapterNotificationsRead()

  useEffect(() => {
    if (userId === undefined) return undefined

    const target = { chapterId, userId }

    function readWhenVisible() {
      if (document.visibilityState === 'visible') mutate(target)
    }

    readWhenVisible()
    document.addEventListener('visibilitychange', readWhenVisible)

    return () => {
      document.removeEventListener('visibilitychange', readWhenVisible)
    }
  }, [chapterId, userId, mutate])
}
