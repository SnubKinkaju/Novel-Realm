import { Query, QueryClient } from '@tanstack/react-query'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { exact, readOptions, under } from '@/lib/api/api.query'

afterEach(() => {
  vi.unstubAllGlobals()
})

function queryOf(key: readonly unknown[]): Query {
  const client = new QueryClient()

  return client.getQueryCache().build(client, { queryKey: key })
}

describe('readOptions', () => {
  it('keys a read by operation and parameters, never by the abort signal', () => {
    const options = readOptions('/api/novels', { query: { q: 'dragon' }, signal: new AbortController().signal })

    expect(options.queryKey).toEqual(['api', 'get', '/api/novels', { query: { q: 'dragon' } }])
  })

  it('reads through the transport with the signal TanStack Query gives', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json([{ id: 1, name: 'Fantasy' }]))

    vi.stubGlobal('fetch', fetchMock)
    const genres = await new QueryClient().query(readOptions('/api/genres'))

    expect(genres).toEqual([{ id: 1, name: 'Fantasy' }])
    expect(fetchMock.mock.calls[0]?.[1]?.signal).toBeInstanceOf(AbortSignal)
  })
})

describe('invalidation filters', () => {
  it('under matches a path and the paths below it only', () => {
    const filter = under('/api/library')

    expect(filter.predicate(queryOf(['api', 'get', '/api/library', {}]))).toBe(true)
    expect(filter.predicate(queryOf(['api', 'get', '/api/library/3', {}]))).toBe(true)
    expect(filter.predicate(queryOf(['api', 'get', '/api/libraryx', {}]))).toBe(false)
    expect(filter.predicate(queryOf(['session']))).toBe(false)
  })

  it('exact matches the named paths whatever their parameters', () => {
    const filter = exact('/api/genres')

    expect(filter.predicate(queryOf(['api', 'get', '/api/genres', { query: {} }]))).toBe(true)
    expect(filter.predicate(queryOf(['api', 'get', '/api/genres/1', {}]))).toBe(false)
  })
})
