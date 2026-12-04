import { openEventStream } from '@/lib/api/api.events'
import type { NotificationStreamResponse } from '@/lib/api/schema'
import { parseNotificationSignal } from './notification-signal.schema'

/** What the holders of the stream do with it: the signal of each event, or null when its data could not be read. */
export interface NotificationStreamListeners {
  onSignal: (signal: NotificationStreamResponse | null) => void
  onReconnect: () => void
}

let holders = 0
let closeStream: (() => void) | null = null

/**
 * Holds the stream of the account's notifications open, and returns what releases the hold. However many components
 * hold it, a tab opens one stream, closed when the last hold is released; the listeners of the first hold serve them
 * all, since the components of one tab share one query cache.
 */
export function holdNotificationStream(listeners: NotificationStreamListeners): () => void {
  holders += 1
  closeStream ??= openEventStream('/api/notifications/stream', {
    events: {
      notification: (data) => {
        listeners.onSignal(parseNotificationSignal(data))
      },
    },
    onReconnect: listeners.onReconnect,
  })

  let released = false

  return () => {
    if (released) return

    released = true
    holders -= 1

    if (holders === 0) {
      closeStream?.()
      closeStream = null
    }
  }
}
