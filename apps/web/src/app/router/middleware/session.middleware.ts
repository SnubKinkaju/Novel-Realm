import type { QueryClient } from '@tanstack/react-query'
import { replace, type MiddlewareFunction } from 'react-router'
import { paths } from '@/lib/routing/paths.constants'
import { sessionQuery } from '@/modules/session'

// A cached session, even stale or invalidated, is what the guards read: only the first navigation waits for the API.
function readSession(client: QueryClient) {
  return client.query({ ...sessionQuery, staleTime: 'static' })
}

// Route guards for the comfort of the visitor only: the API refuses what the session may not do, whatever the page.

/** Sends a signed-out visitor to the sign-in page. */
export function authMiddleware(client: QueryClient): MiddlewareFunction {
  return async () => {
    const user = await readSession(client)

    if (user === null) throw replace(paths.login)
  }
}

/** Sends a signed-in account that is not an administrator home: it is signed in, it only lacks the right. */
export function adminMiddleware(client: QueryClient): MiddlewareFunction {
  return async () => {
    const user = await readSession(client)

    if (user === null) throw replace(paths.login)

    if (!user.admin) throw replace(paths.home)
  }
}

/** Sends a signed-in account away from the sign-in and sign-up pages, to the library sign-in would open. */
export function guestMiddleware(client: QueryClient): MiddlewareFunction {
  return async () => {
    const user = await readSession(client)

    if (user !== null) throw replace(paths.library)
  }
}
