import type { UserResponse } from '@/lib/api/schema'

/** A signed-in account, local unless the change says otherwise. */
export function account(change: Partial<UserResponse> = {}): UserResponse {
  return {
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
    ...change,
  }
}
