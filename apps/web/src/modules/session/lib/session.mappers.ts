import type { LoginResponse, UserResponse } from '@/lib/api/schema'

/** The account a sign-in answers, without its token: the session lives in the HTTP-only cookie the API set. */
export function toSessionUser(login: LoginResponse): UserResponse {
  return {
    id: login.id,
    pseudo: login.pseudo,
    email: login.email,
    bio: login.bio,
    avatarUrl: login.avatarUrl,
    bannerUrl: login.bannerUrl,
    provider: login.provider,
    preferences: login.preferences,
    createdAt: login.createdAt,
    admin: login.admin,
    language: login.language ?? null,
  }
}
