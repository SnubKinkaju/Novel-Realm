import { queryOptions } from '@tanstack/react-query'
import { RouterContextProvider, type MiddlewareFunction } from 'react-router'
import { describe, expect, it } from 'vitest'
import { createQueryClient } from '@/app/bootstrap/query-client.config'
import { guestMiddleware } from '@/app/router/middleware/session.middleware'
import { ApiError } from '@/lib/api/api.error'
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
  language: null,
  preferences: null,
  createdAt: '2026-01-01T00:00:00Z',
  admin: false,
}

function signedInClient() {
  const client = createQueryClient()

  client.setQueryData(sessionQuery.queryKey, MEMBER)

  return client
}

const refused = (status: number) => () => Promise.reject(new ApiError(status, 'refused'))

/** A read of the account's data that the API refuses with this status. */
const refusedRead = (status: number) => queryOptions({ queryKey: ['refused-read', status], queryFn: refused(status) })

/** Whether the guard of the sign-in page lets the visitor through. */
async function signInAllowed(middleware: MiddlewareFunction): Promise<boolean> {
  const args: Parameters<MiddlewareFunction>[0] = {
    request: new Request('http://localhost/login'),
    url: new URL('http://localhost/login'),
    pattern: '/login',
    params: {},
    context: new RouterContextProvider(),
  }
  const outcome: unknown = await Promise.resolve(middleware(args, () => Promise.resolve(undefined))).catch((thrown: unknown) => thrown)

  return !(outcome instanceof Response)
}

describe('createQueryClient', () => {
  it('forgets the session when a read is refused with a 401, so that the sign-in page opens again', async () => {
    const client = signedInClient()

    await client.query(refusedRead(401)).catch(() => undefined)

    expect(client.getQueryData(sessionQuery.queryKey)).toBeNull()
    await expect(signInAllowed(guestMiddleware(client))).resolves.toBe(true)
  })

  it('forgets the session when a write is refused with a 401', async () => {
    const client = signedInClient()

    await client
      .getMutationCache()
      .build(client, { mutationFn: refused(401) })
      .execute(undefined)
      .catch(() => undefined)

    expect(client.getQueryData(sessionQuery.queryKey)).toBeNull()
  })

  it('keeps the session when the API refuses for another reason', async () => {
    const client = signedInClient()

    await client.query(refusedRead(403)).catch(() => undefined)

    expect(client.getQueryData(sessionQuery.queryKey)).toEqual(MEMBER)
    await expect(signInAllowed(guestMiddleware(client))).resolves.toBe(false)
  })
})
