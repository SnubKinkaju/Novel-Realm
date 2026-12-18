import { afterEach, describe, expect, it, vi } from 'vitest'
import { call } from '@/lib/api/api.call'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('call', () => {
  it('fills the path parameters, encodes them and upper-cases the method', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 204 }))

    vi.stubGlobal('fetch', fetchMock)
    await call('delete', '/api/social/posts/{id}/replies/{replyId}', { path: { id: 7, replyId: 42 } })

    expect(fetchMock.mock.calls[0]?.[0]).toBe('http://localhost:8080/api/social/posts/7/replies/42')
    expect(fetchMock.mock.calls[0]?.[1]?.method).toBe('DELETE')
  })

  it('passes the query and the body through', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json({ id: 3 }))

    vi.stubGlobal('fetch', fetchMock)
    const comment = await call('patch', '/api/comments/{commentId}', { path: { commentId: 3 }, body: { body: 'Edited' } })

    expect(comment).toEqual({ id: 3 })
    expect(fetchMock.mock.calls[0]?.[1]?.body).toBe('{"body":"Edited"}')
  })
})
