import { QueryClient } from '@tanstack/react-query'
import { createMemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createRoutes } from '@/app/router/routes/app.routes'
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

const routers: ReturnType<typeof createMemoryRouter>[] = []

afterEach(() => {
  for (const router of routers.splice(0)) router.dispose()
  vi.unstubAllGlobals()
})

/** A router on the real route tree, with the session already known, settled on its first location. */
async function routerAt(path: string, user: UserResponse | null) {
  const client = new QueryClient()

  client.setQueryData(sessionQuery.queryKey, user)
  // The pages read the API as they load: an empty answer is enough for the routing under test.
  vi.stubGlobal(
    'fetch',
    vi.fn<typeof fetch>().mockImplementation(() => Promise.resolve(Response.json([]))),
  )
  const router = createMemoryRouter(createRoutes(client), { initialEntries: [path] })

  routers.push(router)
  router.initialize()
  await settled(router)
  expect(router.state.initialized).toBe(true)
  expect(router.state.navigation.state).toBe('idle')

  return { client, router }
}

/**
 * Resolves once the router has loaded its first location and no navigation is pending. The first location imports
 * its lazy page modules, which a busy full suite can take more than a second to transform: the router says when it is
 * done, where a poll would give up at its own timeout.
 */
function settled(router: ReturnType<typeof createMemoryRouter>) {
  const isSettled = (state: typeof router.state) => state.initialized && state.navigation.state === 'idle'

  return new Promise<void>((resolve) => {
    if (isSettled(router.state)) {
      resolve()

      return
    }

    const unsubscribe = router.subscribe((state) => {
      if (isSettled(state)) {
        unsubscribe()
        resolve()
      }
    })
  })
}

describe('the route tree', () => {
  it('sends a signed-out visitor from a signed-in page to the sign-in page', async () => {
    const { router } = await routerAt('/historique', null)

    expect(router.state.location.pathname).toBe('/login')
  })

  it('opens a signed-in page for an account', async () => {
    const { router } = await routerAt('/historique', MEMBER)

    expect(router.state.location.pathname).toBe('/historique')
  })

  it('opens the notifications of an account, and only of an account', async () => {
    const member = await routerAt('/notifications', MEMBER)
    const visitor = await routerAt('/notifications', null)

    expect(member.router.state.location.pathname).toBe('/notifications')
    expect(visitor.router.state.location.pathname).toBe('/login')
  })

  it('guards again on each navigation inside the signed-in branch', async () => {
    const { client, router } = await routerAt('/historique', MEMBER)

    client.setQueryData(sessionQuery.queryKey, null)
    await router.navigate('/explorer')

    expect(router.state.location.pathname).toBe('/login')
  })
})
