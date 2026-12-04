import { describe, expect, it } from 'vitest'
import { badgeText, bellLabel, headlineOf, metaOf } from '@/modules/notifications/lib/notification-text.helpers'
import { notification } from '../../../../support/notification-fixtures'

const TWO_HOURS_LATER = new Date('2026-12-04T12:00:00Z').getTime()

describe('headlineOf', () => {
  it.each([
    ['COMMENT_REPLY', 'a répondu à votre commentaire'],
    ['MENTION', 'vous mentionne'],
  ] as const)('names the actor of a %s', (type, action) => {
    expect(headlineOf(notification(1, { type }))).toEqual({ actor: 'Alice', action })
  })

  it('names no one for new chapters, and counts them', () => {
    expect(headlineOf(notification(1, { type: 'NEW_CHAPTER', actorPseudo: null }))).toEqual({ actor: null, action: 'Nouveau chapitre' })
    expect(headlineOf(notification(1, { type: 'NEW_CHAPTER', actorPseudo: null, eventCount: 3 }))).toEqual({
      actor: null,
      action: '3 nouveaux chapitres',
    })
  })

  it.each([
    [1, 'Alice', 'a réagi à votre commentaire'],
    [2, 'Alice et 1 autre', 'ont réagi à votre commentaire'],
    [5, 'Alice et 4 autres', 'ont réagi à votre commentaire'],
  ])('groups %i reactions under the latest reader who reacted', (eventCount, actor, action) => {
    expect(headlineOf(notification(1, { type: 'REACTION', eventCount }))).toEqual({ actor, action })
  })

  it('stands in for an actor whose pseudo is missing', () => {
    expect(headlineOf(notification(1, { actorPseudo: '  ' })).actor).toBe('Quelqu’un')
  })
})

describe('metaOf', () => {
  it('names the novel, the chapter and when', () => {
    expect(metaOf(notification(1), TWO_HOURS_LATER)).toBe('Dune · Chap. 12 · il y a 2 heures')
  })

  it('leaves out what the notification does not name', () => {
    expect(metaOf(notification(1, { novelTitle: null, chapterNumber: null }), TWO_HOURS_LATER)).toBe('il y a 2 heures')
  })
})

describe('the bell', () => {
  it('caps its badge past nine', () => {
    expect(badgeText(3)).toBe('3')
    expect(badgeText(10)).toBe('9+')
  })

  it('tells a screen reader how many are unread', () => {
    expect(bellLabel(0)).toBe('Notifications')
    expect(bellLabel(1)).toBe('Notifications, 1 non lue')
    expect(bellLabel(12)).toBe('Notifications, 12 non lues')
  })
})
