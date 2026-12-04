import { call } from '@/lib/api/api.call'
import type { LoginRequest, UserResponse } from '@/lib/api/schema'
import { API_ORIGIN } from '@/lib/config/api.constants'
import { hydratePreferences } from '@/modules/preferences'
import { toSessionUser } from './session.mappers'

/**
 * The signed-in account, or null when there is none. Any failure reads as signed out, as it always has: the login page
 * is where a visitor recovers. The account's preferences are applied to the device on the way.
 */
export async function fetchSessionUser(signal?: AbortSignal): Promise<UserResponse | null> {
  const user = await call('get', '/api/users/me', { signal }).catch(() => null)

  if (user !== null) hydratePreferences(user.preferences)

  return user
}

/** Signs in with an email and a password; the API sets the session cookie. */
export async function signIn(credentials: LoginRequest): Promise<UserResponse> {
  const user = toSessionUser(await call('post', '/api/auth/login', { body: credentials }))

  hydratePreferences(user.preferences)

  return user
}

export async function signOut(): Promise<void> {
  await call('post', '/api/auth/logout')
}

/** Leaves the site for Google's consent screen, through the API's OAuth2 endpoint outside `/api`. */
export function signInWithGoogle(): void {
  window.location.href = `${API_ORIGIN}/oauth2/authorization/google`
}
