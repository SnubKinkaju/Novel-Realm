import type { NotificationResponse, PageResponseNotificationResponse } from '@/lib/api/schema'

const CREATED_AT = '2026-12-04T10:00:00Z'

/** A reply of Alice to a chapter comment of the reader, on chapter 12 (id 120) of novel 7, unread. */
export function notification(id: number, overrides: Partial<NotificationResponse> = {}): NotificationResponse {
  return {
    id,
    seq: id,
    type: 'COMMENT_REPLY',
    read: false,
    actorId: 2,
    actorPseudo: 'Alice',
    actorAvatarUrl: null,
    novelId: 7,
    novelTitle: 'Dune',
    novelCoverUrl: null,
    chapterId: 120,
    chapterNumber: 12,
    chapterTitle: 'Arrakis',
    commentKind: 'CHAPTER_COMMENT',
    commentId: 900,
    blockIndex: null,
    excerpt: 'Bien vu !',
    eventCount: 1,
    createdAt: CREATED_AT,
    ...overrides,
  }
}

export function notificationPage(content: NotificationResponse[], page = 0, totalPages = 1): PageResponseNotificationResponse {
  return { content, page, size: 20, totalPages, totalElements: content.length }
}
