import { z } from 'zod'
import type { NotificationStreamResponse } from '@/lib/api/schema'

const signalSchema: z.ZodType<NotificationStreamResponse> = z.object({
  seq: z.number(),
  unreadCount: z.number().int().nonnegative(),
})

/**
 * What the stream of notifications says when one is created, grows or is read, its order and the new unread count, in
 * the data of a `notification` event; null when the data is not that.
 */
export function parseNotificationSignal(data: unknown): NotificationStreamResponse | null {
  const parsed = signalSchema.safeParse(data)

  return parsed.success ? parsed.data : null
}
