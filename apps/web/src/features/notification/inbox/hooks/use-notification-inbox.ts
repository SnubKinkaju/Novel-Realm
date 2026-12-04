import { useInfiniteQuery } from '@tanstack/react-query'
import { useState } from 'react'
import type { NotificationResponse, PageResponseNotificationResponse } from '@/lib/api/schema'
import { notificationPagesQuery } from '@/modules/notifications'

function contentOf(page: PageResponseNotificationResponse): NotificationResponse[] {
  return page.content
}

/** The notifications of the page, all of them or the unread ones only, loaded page after page. */
export function useNotificationInbox() {
  const [unreadOnly, setUnreadOnly] = useState(false)
  const pages = useInfiniteQuery(notificationPagesQuery(unreadOnly))

  return {
    unreadOnly,
    setUnreadOnly,
    notifications: pages.data?.pages.flatMap(contentOf),
    error: pages.error,
    hasMore: pages.hasNextPage,
    loadingMore: pages.isFetchingNextPage,
    loadMore: () => {
      if (pages.hasNextPage && !pages.isFetchingNextPage) void pages.fetchNextPage()
    },
  }
}
