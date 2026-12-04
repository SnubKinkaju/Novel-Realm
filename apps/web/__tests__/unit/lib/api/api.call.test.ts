import { afterEach, describe, expect, it, vi } from 'vitest'
import { call } from '@/lib/api/api.call'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('call', () => {
  it('fills the path parameters, encodes them and upper-cases the method', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 204 }))

    vi.stubGlobal('fetch', fetchMock)
    await call('delete', '/api/categories/{id}/novels/{novelId}', { path: { id: 7, novelId: 42 } })

    expect(fetchMock.mock.calls[0]?.[0]).toBe('http://localhost:8080/api/categories/7/novels/42')
    expect(fetchMock.mock.calls[0]?.[1]?.method).toBe('DELETE')
  })

  it('passes the query and the body through', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json({ id: 3 }))

    vi.stubGlobal('fetch', fetchMock)
    const entry = await call('patch', '/api/library/{novelId}', { path: { novelId: 3 }, body: { status: 'READING' } })

    expect(entry).toEqual({ id: 3 })
    expect(fetchMock.mock.calls[0]?.[1]?.body).toBe('{"status":"READING"}')
  })
})
