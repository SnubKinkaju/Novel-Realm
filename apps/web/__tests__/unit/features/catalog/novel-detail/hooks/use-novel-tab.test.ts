import { act, renderHook } from '@testing-library/react'
import { withNuqsTestingAdapter, type UrlUpdateEvent } from 'nuqs/adapters/testing'
import { describe, expect, it, vi } from 'vitest'
import { useNovelTab } from '@/features/catalog/novel-detail/hooks/use-novel-tab'

describe('useNovelTab', () => {
  it('opens on the chapters unless the URL names the reviews', () => {
    const { result: chapters } = renderHook(() => useNovelTab(), { wrapper: withNuqsTestingAdapter({ searchParams: '?tab=other' }) })
    const { result: reviews } = renderHook(() => useNovelTab(), { wrapper: withNuqsTestingAdapter({ searchParams: '?tab=avis' }) })

    expect(chapters.current[0]).toBe('chapitres')
    expect(reviews.current[0]).toBe('avis')
  })

  it('writes the reviews tab in place, and the chapters tab as no parameter', async () => {
    const onUrlUpdate = vi.fn<(event: UrlUpdateEvent) => void>()
    const { result } = renderHook(() => useNovelTab(), { wrapper: withNuqsTestingAdapter({ onUrlUpdate, hasMemory: true }) })

    await act(async () => {
      await result.current[1]('avis')
    })
    expect(onUrlUpdate.mock.calls.at(-1)?.[0]).toMatchObject({ queryString: '?tab=avis', options: { history: 'replace' } })

    await act(async () => {
      await result.current[1]('chapitres')
    })
    expect(onUrlUpdate.mock.calls.at(-1)?.[0].queryString).toBe('')
  })
})
