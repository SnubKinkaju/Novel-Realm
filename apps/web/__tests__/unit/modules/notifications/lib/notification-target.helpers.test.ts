import { describe, expect, it } from 'vitest'
import { targetOf } from '@/modules/notifications/lib/notification-target.helpers'
import { notification } from '../../../../support/notification-fixtures'

describe('targetOf', () => {
  it('leads to the chapter a reply, a mention or a new chapter is about', () => {
    expect(targetOf(notification(1))).toBe('/novels/7/chapters/120')
    expect(targetOf(notification(2, { type: 'NEW_CHAPTER', commentKind: null, commentId: null }))).toBe('/novels/7/chapters/120')
  })

  it('leads to the novel when no chapter is named', () => {
    expect(targetOf(notification(1, { chapterId: null }))).toBe('/novels/7')
  })

  it('leads nowhere once the novel is gone', () => {
    expect(targetOf(notification(1, { novelId: null }))).toBeNull()
  })
})
