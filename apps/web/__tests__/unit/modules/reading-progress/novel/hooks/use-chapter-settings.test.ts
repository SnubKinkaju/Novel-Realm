import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { useChapterSettings } from '@/modules/reading-progress'
import { INHERITED_VIEW, STANDARD_VIEW } from '@/modules/reading-progress/novel/lib/chapter-view.helpers'
import { clientWrapper, testQueryClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

const view = '/api/reading/novels/7/chapter-list'
const account = '/api/reading/chapter-list/default'

afterEach(() => {
  vi.unstubAllGlobals()
})

it('edits a sparse novel override and resets the account independently', async () => {
  const overrides = { ...INHERITED_VIEW, readFilter: 'UNREAD' }
  const fetchMock = stubApi({
    [`GET ${view}`]: { account: STANDARD_VIEW, overrides, effective: { ...STANDARD_VIEW, readFilter: 'UNREAD' } },
    [`PUT ${view}`]: null,
    [`PUT ${account}`]: null,
  })
  const { result } = renderHook(() => useChapterSettings(7), { wrapper: clientWrapper(testQueryClient()) })

  await waitFor(() => {
    expect(result.current.value.readFilter).toBe('UNREAD')
  })
  expect(result.current.customView).toBe(true)
  act(() => {
    result.current.change({ sortBy: 'ADDED_AT' })
  })
  await waitFor(() => {
    expect(writesOf(fetchMock)).toEqual([{ route: `PUT ${view}`, body: { ...overrides, sortBy: 'ADDED_AT' } }])
  })
  act(() => {
    result.current.setAccount(true)
  })
  expect(result.current.value.readFilter).toBe('ALL')
  act(() => {
    result.current.reset()
  })
  await waitFor(() => {
    expect(writesOf(fetchMock).at(-1)).toEqual({ route: `PUT ${account}`, body: INHERITED_VIEW })
  })
})
