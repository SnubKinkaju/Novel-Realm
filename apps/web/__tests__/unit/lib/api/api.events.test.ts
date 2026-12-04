import { afterEach, describe, expect, it, vi } from 'vitest'
import { openEventStream } from '@/lib/api/api.events'
import { openSources, stubEventSource } from '../../../support/fake-event-source'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('openEventStream', () => {
  it('opens the stream of the path with the session cookie, then closes it', () => {
    const sources = stubEventSource()
    const close = openEventStream('/api/chapters/{chapterId}/live', { events: {} }, { path: { chapterId: 42 } })

    expect(sources).toHaveLength(1)
    expect(sources[0]?.url).toBe('http://localhost:8080/api/chapters/42/live')
    expect(sources[0]?.withCredentials).toBe(true)

    close()

    expect(openSources()).toEqual([])
  })

  it('hands each named event its parsed data, and null for data that is not JSON', () => {
    const sources = stubEventSource()
    const received: unknown[] = []

    openEventStream('/api/notifications/stream', { events: { notification: (data) => received.push(data) } })
    sources[0]?.emit('notification', { seq: 3, unreadCount: 2 })
    sources[0]?.emit('notification', 'not json')
    sources[0]?.emit('other', { seq: 4 })

    expect(received).toEqual([{ seq: 3, unreadCount: 2 }, null])
  })

  it('tells a reconnection apart from the first opening', () => {
    const sources = stubEventSource()
    const onReconnect = vi.fn()

    openEventStream('/api/notifications/stream', { events: {}, onReconnect })
    sources[0]?.open()

    expect(onReconnect).not.toHaveBeenCalled()

    sources[0]?.open()

    expect(onReconnect).toHaveBeenCalledOnce()
  })

  it('opens nothing where the browser has no EventSource', () => {
    vi.stubGlobal('EventSource', undefined)

    const close = openEventStream('/api/notifications/stream', { events: {} })

    expect(() => {
      close()
    }).not.toThrow()
  })
})
