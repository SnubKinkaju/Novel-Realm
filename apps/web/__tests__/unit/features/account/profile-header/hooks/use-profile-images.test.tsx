import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useProfileImages } from '@/features/account/profile-header/hooks/use-profile-images'
import { sessionQuery } from '@/modules/session'
import { account } from '../../../../../support/account-fixtures'
import { clientWrapper, testQueryClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

function renderImages() {
  const client = testQueryClient()

  client.setQueryData(sessionQuery.queryKey, account())

  return { client, ...renderHook(() => useProfileImages(), { wrapper: clientWrapper(client) }) }
}

const png = () => new File(['x'], 'avatar.png', { type: 'image/png' })

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('useProfileImages', () => {
  it('uploads a picked avatar and makes the answered account the session', async () => {
    const fetchMock = stubApi({ 'POST /api/users/me/avatar': account({ avatarUrl: '/uploads/avatar.png' }) })
    const { client, result } = renderImages()

    act(() => {
      result.current.pick('avatar', png())
    })

    await waitFor(() => {
      expect(client.getQueryData(sessionQuery.queryKey)?.avatarUrl).toBe('/uploads/avatar.png')
    })
    expect(writesOf(fetchMock).map(({ route }) => route)).toEqual(['POST /api/users/me/avatar'])
    expect(result.current.busy).toBeNull()
  })

  it('refuses a file of another format without sending it', () => {
    const fetchMock = stubApi({})
    const { result } = renderImages()

    act(() => {
      result.current.pick('banner', new File(['x'], 'banner.gif', { type: 'image/gif' }))
    })

    expect(result.current.problem).toBe('Format non pris en charge (JPG, PNG ou WebP)')
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('shows why a removal failed, and forgets it at the next change', async () => {
    stubApi({
      'DELETE /api/users/me/banner': () => {
        throw new Error('Serveur indisponible')
      },
      'POST /api/users/me/banner': account({ bannerUrl: '/uploads/banner.png' }),
    })
    const { result } = renderImages()

    act(() => {
      result.current.remove('banner')
    })
    await waitFor(() => {
      expect(result.current.problem).toBe('Serveur indisponible')
    })
    act(() => {
      result.current.pick('banner', png())
    })

    expect(result.current.problem).toBeNull()
    expect(result.current.busy).toBe('banner')
  })
})
