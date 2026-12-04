import { afterEach, describe, expect, it, vi } from 'vitest'
import { holdNotificationStream } from '@/modules/notifications/lib/notification-stream.service'
import { openSources, stubEventSource } from '../../../../support/fake-event-source'

const listeners = () => ({ onSignal: vi.fn(), onReconnect: vi.fn() })

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('holdNotificationStream', () => {
  it('opens one stream for every hold of the tab, and closes it with the last', () => {
    const sources = stubEventSource()
    const releaseFirst = holdNotificationStream(listeners())
    const releaseSecond = holdNotificationStream(listeners())

    expect(sources).toHaveLength(1)
    expect(sources[0]?.url).toBe('http://localhost:8080/api/notifications/stream')

    releaseFirst()
    releaseFirst()

    expect(openSources()).toHaveLength(1)

    releaseSecond()

    expect(openSources()).toEqual([])
  })

  it('opens a new stream for a hold after the last was released', () => {
    const sources = stubEventSource()

    holdNotificationStream(listeners())()
    const release = holdNotificationStream(listeners())

    expect(sources).toHaveLength(2)
    expect(openSources()).toEqual([sources[1]])

    release()
  })

  it('hands on the signal of each event, and null for one it cannot read', () => {
    const sources = stubEventSource()
    const held = listeners()
    const release = holdNotificationStream(held)

    sources[0]?.emit('notification', { seq: 8, unreadCount: 3 })
    sources[0]?.emit('notification', { seq: 9 })

    expect(held.onSignal.mock.calls).toEqual([[{ seq: 8, unreadCount: 3 }], [null]])

    release()
  })
})
