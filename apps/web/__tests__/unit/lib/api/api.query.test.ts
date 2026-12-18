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
    const options = readOptions('/api/me/quotes', { query: { q: 'dragon' }, signal: new AbortController().signal })

    expect(options.queryKey).toEqual(['api', 'get', '/api/me/quotes', { query: { q: 'dragon' } }])
  })

  it('reads through the transport with the signal TanStack Query gives', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json({ version: '1.8.0' }))

    vi.stubGlobal('fetch', fetchMock)
    const release = await new QueryClient().query(readOptions('/api/releases/latest'))

    expect(release).toEqual({ version: '1.8.0' })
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
    const filter = exact('/api/releases/latest')

    expect(filter.predicate(queryOf(['api', 'get', '/api/releases/latest', { query: {} }]))).toBe(true)
    expect(filter.predicate(queryOf(['api', 'get', '/api/releases/latest/1', {}]))).toBe(false)
  })
})
