import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { stubApi, writesOf } from '../../../../../support/stub-api'
import { useImportNovel, useTriggerSync } from '@/features/ingestion/import/hooks/ingestion.mutations'
import { ingestionStatusQuery } from '@/features/ingestion/live-extraction/hooks/ingestion.queries'

const JOB = { accepted: true, source: 'chikari', target: 'a b', message: 'Mis en file.' }

function renderMutations() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>

  client.setQueryData(ingestionStatusQuery().queryKey, { active: null, queue: [] })

  return { client, ...renderHook(() => ({ importNovel: useImportNovel(), sync: useTriggerSync() }), { wrapper }) }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('ingestion mutations', () => {
  it('imports a novel by its encoded slug, then refreshes the status', async () => {
    const fetchMock = stubApi({ 'POST /api/admin/ingestion/novels/a%20b': JOB })
    const { client, result } = renderMutations()

    await act(() => result.current.importNovel.mutateAsync('a b'))

    expect(writesOf(fetchMock).map(({ route }) => route)).toEqual(['POST /api/admin/ingestion/novels/a%20b'])
    expect(client.getQueryState(ingestionStatusQuery().queryKey)?.isInvalidated).toBe(true)
  })

  it('starts a synchronisation, then refreshes the status', async () => {
    const fetchMock = stubApi({ 'POST /api/admin/ingestion/sync': JOB })
    const { client, result } = renderMutations()

    await act(() => result.current.sync.mutateAsync())

    expect(writesOf(fetchMock).map(({ route }) => route)).toEqual(['POST /api/admin/ingestion/sync'])
    expect(client.getQueryState(ingestionStatusQuery().queryKey)?.isInvalidated).toBe(true)
  })
})
