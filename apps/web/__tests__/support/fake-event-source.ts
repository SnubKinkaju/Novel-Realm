import { vi } from 'vitest'

type Listener = (event: MessageEvent) => void

/**
 * An EventSource of the test: it records what opened it, and the test plays the API's side with `open` and `emit`.
 * jsdom has none, so `stubEventSource` puts this one in its place.
 */
export class FakeEventSource {
  static readonly opened: FakeEventSource[] = []

  readonly url: string
  readonly withCredentials: boolean
  closed = false
  private readonly listeners = new Map<string, Listener[]>()

  constructor(url: string | URL, init?: EventSourceInit) {
    this.url = String(url)
    this.withCredentials = init?.withCredentials ?? false
    FakeEventSource.opened.push(this)
  }

  addEventListener(type: string, listener: Listener): void {
    this.listeners.set(type, [...(this.listeners.get(type) ?? []), listener])
  }

  close(): void {
    this.closed = true
  }

  /** The stream opens, or opens again after a cut. */
  open(): void {
    this.dispatch('open', '')
  }

  /** The API sends an event; an object is sent as its JSON, a string as it is. */
  emit(type: string, data: object | string): void {
    this.dispatch(type, typeof data === 'string' ? data : JSON.stringify(data))
  }

  private dispatch(type: string, data: string): void {
    for (const listener of this.listeners.get(type) ?? []) listener(new MessageEvent(type, { data }))
  }
}

/** Puts the fake in place of EventSource, forgetting the sources of the tests before. */
export function stubEventSource(): typeof FakeEventSource.opened {
  FakeEventSource.opened.length = 0
  vi.stubGlobal('EventSource', FakeEventSource)

  return FakeEventSource.opened
}

/** The sources still open, in the order they opened. */
export function openSources(): FakeEventSource[] {
  return FakeEventSource.opened.filter((source) => !source.closed)
}
