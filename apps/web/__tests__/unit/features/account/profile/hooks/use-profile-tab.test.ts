import { act, renderHook } from '@testing-library/react'
import { withNuqsTestingAdapter, type UrlUpdateEvent } from 'nuqs/adapters/testing'
import { describe, expect, it, vi } from 'vitest'
import { useProfileTab } from '@/features/account/profile/hooks/use-profile-tab'

describe('useProfileTab', () => {
  it('opens on the Profile tab unless the URL names another one', () => {
    const { result: unknown } = renderHook(() => useProfileTab(), { wrapper: withNuqsTestingAdapter({ searchParams: '?tab=other' }) })
    const { result: account } = renderHook(() => useProfileTab(), { wrapper: withNuqsTestingAdapter({ searchParams: '?tab=compte' }) })

    expect(unknown.current[0]).toBe('profil')
    expect(account.current[0]).toBe('compte')
  })

  it('writes a tab in place, and the Profile tab as no parameter', async () => {
    const onUrlUpdate = vi.fn<(event: UrlUpdateEvent) => void>()
    const { result } = renderHook(() => useProfileTab(), { wrapper: withNuqsTestingAdapter({ onUrlUpdate, hasMemory: true }) })

    await act(async () => {
      await result.current[1]('apparence')
    })
    expect(onUrlUpdate.mock.calls.at(-1)?.[0]).toMatchObject({ queryString: '?tab=apparence', options: { history: 'replace' } })

    await act(async () => {
      await result.current[1]('profil')
    })
    expect(onUrlUpdate.mock.calls.at(-1)?.[0].queryString).toBe('')
  })
})
