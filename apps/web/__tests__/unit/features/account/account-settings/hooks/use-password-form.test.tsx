import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { usePasswordForm } from '@/features/account/account-settings/hooks/use-password-form'
import { clientWrapper, testQueryClient } from '../../../../../support/render-with-client'

function answerWith(response: Response) {
  const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(response)

  vi.stubGlobal('fetch', fetchMock)

  return fetchMock
}

function fillPasswordForm() {
  const { result } = renderHook(() => usePasswordForm(), { wrapper: clientWrapper(testQueryClient()) })

  act(() => {
    result.current.edit('current', 'old password')
    result.current.edit('next', 'new password')
    result.current.edit('confirmation', 'new password')
  })

  return { result }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('usePasswordForm', () => {
  it('sends the change and empties the fields once the API accepts it', async () => {
    const fetchMock = answerWith(new Response(null, { status: 204 }))
    const { result } = fillPasswordForm()

    act(() => {
      result.current.submit()
    })

    await waitFor(() => {
      expect(result.current.succeeded).toBe(true)
    })
    expect(fetchMock.mock.calls[0]?.[1]?.body).toBe(JSON.stringify({ currentPassword: 'old password', newPassword: 'new password' }))
    expect(result.current.draft).toEqual({ current: '', next: '', confirmation: '' })
  })

  it('says the current password is wrong when the API answers 403, and keeps the fields', async () => {
    answerWith(Response.json({ message: 'Mot de passe actuel incorrect' }, { status: 403 }))
    const { result } = fillPasswordForm()

    act(() => {
      result.current.submit()
    })

    await waitFor(() => {
      expect(result.current.failure).toBe('Mot de passe actuel incorrect.')
    })
    expect(result.current.draft.current).toBe('old password')
  })
})
