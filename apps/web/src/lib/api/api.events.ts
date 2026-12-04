import { API_ORIGIN } from '@/lib/config/api.constants'
import { fillPath, type OptionsArg } from './api.call'
import type { ApiPath, Operation } from './api.paths'

/** What a stream of the API does with what it receives: one handler per event name, given the parsed JSON data. */
export interface EventStreamListeners {
  events: Record<string, (data: unknown) => void>
  /** Called each time the browser opens the stream again after a cut: what the API sent meanwhile is lost. */
  onReconnect?: () => void
}

function parseData(raw: unknown): unknown {
  if (typeof raw !== 'string') return null

  try {
    const data: unknown = JSON.parse(raw)

    return data
  } catch {
    return null
  }
}

/**
 * Opens a stream of server-sent events of the API with the session cookie, and returns what closes it. The browser
 * reconnects by itself after a cut or the API's timeout. Where the browser has no EventSource, nothing opens.
 */
export function openEventStream<P extends ApiPath<'get'>>(
  path: P,
  listeners: EventStreamListeners,
  ...args: OptionsArg<Operation<P, 'get'>>
): () => void {
  if (typeof EventSource === 'undefined') return () => undefined

  const params = (args[0] ?? {}) as { path?: Record<string, string | number> }
  const source = new EventSource(`${API_ORIGIN}${fillPath(path, params.path)}`, { withCredentials: true })
  let opened = false

  source.addEventListener('open', () => {
    if (opened) listeners.onReconnect?.()

    opened = true
  })

  for (const [name, handle] of Object.entries(listeners.events)) {
    source.addEventListener(name, (event: MessageEvent) => {
      handle(parseData(event.data))
    })
  }

  return () => {
    source.close()
  }
}
