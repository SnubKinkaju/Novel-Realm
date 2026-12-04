import { QueryClientProvider, type QueryClient } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, useLocation } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useDeleteAccount, useLeaveAccount } from '@/features/account/account-settings/hooks/account.mutations'
import { sessionQuery } from '@/modules/session'
import { account } from '../../../../../support/account-fixtures'
import { testQueryClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

function signedIn(): QueryClient {
  const client = testQueryClient()

  client.setQueryData(sessionQuery.queryKey, account())

  return client
}

function onProfile(client: QueryClient) {
  return function ProfileWrapper({ children }: Readonly<{ children: ReactNode }>) {
    return (
      <QueryClientProvider client={client}>
        <MemoryRouter initialEntries={['/profil']}>{children}</MemoryRouter>
      </QueryClientProvider>
    )
  }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useDeleteAccount', () => {
  it('deletes the account, signs out and opens the sign-in page', async () => {
    const fetchMock = stubApi({ 'DELETE /api/users/me': null, 'POST /api/auth/logout': null })
    const client = signedIn()
    const { result } = renderHook(() => ({ deletion: useDeleteAccount(), path: useLocation().pathname }), { wrapper: onProfile(client) })

    act(() => {
      result.current.deletion.mutate()
    })

    await waitFor(() => {
      expect(result.current.path).toBe('/login')
    })
    expect(writesOf(fetchMock).map(({ route }) => route)).toEqual(['DELETE /api/users/me', 'POST /api/auth/logout'])
    expect(client.getQueryData(sessionQuery.queryKey)).toBeNull()
  })

  it('stays on the profile with the session when the deletion fails', async () => {
    stubApi({})
    const client = signedIn()
    const { result } = renderHook(() => ({ deletion: useDeleteAccount(), path: useLocation().pathname }), { wrapper: onProfile(client) })

    act(() => {
      result.current.deletion.mutate()
    })

    await waitFor(() => {
      expect(result.current.deletion.isError).toBe(true)
    })
    expect(result.current.path).toBe('/profil')
    expect(client.getQueryData(sessionQuery.queryKey)).not.toBeNull()
  })
})

describe('useLeaveAccount', () => {
  it('signs out of this device and opens the sign-in page', async () => {
    const fetchMock = stubApi({ 'POST /api/auth/logout': null })
    const client = signedIn()
    const { result } = renderHook(() => ({ leave: useLeaveAccount(), path: useLocation().pathname }), { wrapper: onProfile(client) })

    act(() => {
      result.current.leave.mutate()
    })

    await waitFor(() => {
      expect(result.current.path).toBe('/login')
    })
    expect(writesOf(fetchMock).map(({ route }) => route)).toEqual(['POST /api/auth/logout'])
    expect(client.getQueryData(sessionQuery.queryKey)).toBeNull()
  })
})
