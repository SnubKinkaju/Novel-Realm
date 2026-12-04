import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useProfileForm } from '@/features/account/profile-form/hooks/use-profile-form'
import { sessionQuery } from '@/modules/session'
import { account } from '../../../../../support/account-fixtures'
import { clientWrapper, testQueryClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

function renderForm() {
  const client = testQueryClient()
  const user = account({ pseudo: 'reader', bio: 'Une bio' })

  client.setQueryData(sessionQuery.queryKey, user)

  return { client, ...renderHook(() => useProfileForm(user), { wrapper: clientWrapper(client) }) }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useProfileForm', () => {
  it('saves only what changed, then starts again from the account the API answers', async () => {
    const fetchMock = stubApi({ 'PATCH /api/users/me': account({ pseudo: 'lectrice', bio: 'Une bio' }) })
    const { client, result } = renderForm()

    act(() => {
      result.current.edit({ pseudo: '  lectrice ' })
    })
    act(() => {
      result.current.save()
    })

    await waitFor(() => {
      expect(result.current.update.isSuccess).toBe(true)
    })
    expect(writesOf(fetchMock)).toEqual([{ route: 'PATCH /api/users/me', body: { pseudo: 'lectrice' } }])
    expect(client.getQueryData(sessionQuery.queryKey)?.pseudo).toBe('lectrice')
    expect(result.current.draft).toEqual({ pseudo: 'lectrice', bio: 'Une bio' })
  })

  it('sends nothing while the pseudo is too short', () => {
    const fetchMock = stubApi({})
    const { result } = renderForm()

    act(() => {
      result.current.edit({ pseudo: 'ab' })
    })
    act(() => {
      result.current.save()
    })

    expect(result.current.canSave).toBe(false)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('cancels back to the account', () => {
    stubApi({})
    const { result } = renderForm()

    act(() => {
      result.current.edit({ bio: 'Autre chose' })
    })
    expect(result.current.dirty).toBe(true)
    act(() => {
      result.current.cancel()
    })

    expect(result.current.draft).toEqual({ pseudo: 'reader', bio: 'Une bio' })
    expect(result.current.dirty).toBe(false)
  })
})
