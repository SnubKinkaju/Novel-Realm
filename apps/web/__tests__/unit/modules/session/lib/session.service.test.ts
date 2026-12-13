import { afterEach, describe, expect, it, vi } from 'vitest'
import { fetchSessionUser, signIn } from '@/modules/session/lib/session.service'

const USER = {
  id: 1,
  pseudo: 'reader',
  email: 'reader@example.test',
  bio: null,
  avatarUrl: null,
  bannerUrl: null,
  provider: 'LOCAL',
  preferences: { accent: 'azure' },
  createdAt: '2026-01-01T00:00:00Z',
  admin: false,
  language: null,
}

afterEach(() => {
  vi.unstubAllGlobals()
  localStorage.clear()
  document.getElementById('accent-vars')?.remove()
})

describe('fetchSessionUser', () => {
  it('answers the account and applies its preferences to the device', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json(USER)))

    await expect(fetchSessionUser()).resolves.toEqual(USER)
    expect(localStorage.getItem('app-accent')).toBe('azure')
  })

  it('answers null when the visitor is signed out', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 401 })))

    await expect(fetchSessionUser()).resolves.toBeNull()
  })
})

describe('signIn', () => {
  it('keeps the account and leaves the token to the cookie', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({ ...USER, token: 'jwt' })))

    const user = await signIn({ email: USER.email, password: 'secret' })

    expect(user).toEqual(USER)
    expect(user).not.toHaveProperty('token')
  })
})
