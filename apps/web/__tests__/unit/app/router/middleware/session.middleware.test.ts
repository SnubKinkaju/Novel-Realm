import { QueryClient } from '@tanstack/react-query'
import { RouterContextProvider, type MiddlewareFunction } from 'react-router'
import { describe, expect, it } from 'vitest'
import { adminMiddleware, authMiddleware, guestMiddleware } from '@/app/router/middleware/session.middleware'
import type { UserResponse } from '@/lib/api/schema'
import { sessionQuery } from '@/modules/session'

const MEMBER: UserResponse = {
  id: 1,
  pseudo: 'reader',
  email: 'reader@example.test',
  bio: null,
  avatarUrl: null,
  bannerUrl: null,
  provider: 'LOCAL',
  preferences: null,
  createdAt: '2026-01-01T00:00:00Z',
  admin: false,
  language: null,
}
const ADMIN = { ...MEMBER, admin: true }

function clientWith(user: UserResponse | null): QueryClient {
  const client = new QueryClient()

  client.setQueryData(sessionQuery.queryKey, user)

  return client
}

/** Where the middleware sends the visitor, or null when it lets the route through. */
async function redirectOf(middleware: MiddlewareFunction): Promise<string | null> {
  const args: Parameters<MiddlewareFunction>[0] = {
    request: new Request('http://localhost/'),
    url: new URL('http://localhost/'),
    pattern: '/',
    params: {},
    context: new RouterContextProvider(),
  }
  const outcome: unknown = await Promise.resolve(middleware(args, () => Promise.resolve(undefined))).catch((thrown: unknown) => thrown)

  return outcome instanceof Response ? outcome.headers.get('Location') : null
}

describe('session middleware', () => {
  it('auth sends a signed-out visitor to the sign-in page', async () => {
    await expect(redirectOf(authMiddleware(clientWith(null)))).resolves.toBe('/login')
    await expect(redirectOf(authMiddleware(clientWith(MEMBER)))).resolves.toBeNull()
  })

  it('admin sends a member home and lets an administrator through', async () => {
    await expect(redirectOf(adminMiddleware(clientWith(MEMBER)))).resolves.toBe('/')
    await expect(redirectOf(adminMiddleware(clientWith(null)))).resolves.toBe('/login')
    await expect(redirectOf(adminMiddleware(clientWith(ADMIN)))).resolves.toBeNull()
  })

  it('guest sends a signed-in account to its library', async () => {
    await expect(redirectOf(guestMiddleware(clientWith(MEMBER)))).resolves.toBe('/novels')
    await expect(redirectOf(guestMiddleware(clientWith(null)))).resolves.toBeNull()
  })
})
