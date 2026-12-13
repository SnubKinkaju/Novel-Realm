import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiFetch } from '@/lib/api/api.client'
import { ApiError } from '@/lib/api/api.error'

const ORIGIN = 'http://localhost:8080'

function answer(status: number, body?: unknown): Response {
  return new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function stubFetch(response: Response) {
  const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(response)

  vi.stubGlobal('fetch', fetchMock)

  return fetchMock
}

function sentInit(fetchMock: ReturnType<typeof stubFetch>): RequestInit {
  return fetchMock.mock.calls[0]?.[1] ?? {}
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('apiFetch', () => {
  it('sends the session cookie to the API origin and returns the JSON body', async () => {
    const fetchMock = stubFetch(answer(200, { id: 1 }))

    await expect(apiFetch('/api/genres', { method: 'GET' })).resolves.toEqual({ id: 1 })
    expect(fetchMock).toHaveBeenCalledWith(`${ORIGIN}/api/genres`, expect.objectContaining({ method: 'GET', credentials: 'include' }))
  })

  it('writes the query string, repeating arrays and leaving out absent values', async () => {
    const fetchMock = stubFetch(answer(200, []))

    await apiFetch('/api/novels', { method: 'GET', query: { q: 'dragon blade', page: 0, genreId: undefined, status: null, ids: [1, 2] } })
    expect(fetchMock.mock.calls[0]?.[0]).toBe(`${ORIGIN}/api/novels?q=dragon+blade&page=0&ids=1&ids=2`)
  })

  it('sends a plain body as JSON', async () => {
    const fetchMock = stubFetch(answer(200, {}))

    await apiFetch('/api/auth/login', { method: 'POST', body: { email: 'a@b.c', password: 'secret' } })
    expect(sentInit(fetchMock).body).toBe('{"email":"a@b.c","password":"secret"}')
    expect(sentInit(fetchMock).headers).toEqual({ 'Content-Type': 'application/json', 'Accept-Language': 'fr' })
  })

  it('sends a body holding a file as multipart, without a Content-Type of its own', async () => {
    const fetchMock = stubFetch(answer(200, {}))
    const file = new Blob(['image'], { type: 'image/png' })

    await apiFetch('/api/users/me/avatar', { method: 'POST', body: { file } })
    const body = sentInit(fetchMock).body

    expect(body).toBeInstanceOf(FormData)
    expect((body as FormData).get('file')).toBeInstanceOf(Blob)
    expect(sentInit(fetchMock).headers).toEqual({ 'Accept-Language': 'fr' })
  })

  it('answers null for a 204', async () => {
    stubFetch(answer(204))

    await expect(apiFetch('/api/auth/logout', { method: 'POST' })).resolves.toBeNull()
  })

  it('throws an ApiError carrying the status and the message of the API', async () => {
    stubFetch(answer(401, { status: 401, message: 'Email ou mot de passe incorrect', timestamp: '2026-12-04T00:00:00Z' }))

    const failure = apiFetch('/api/auth/login', { method: 'POST', body: {} })

    await expect(failure).rejects.toBeInstanceOf(ApiError)
    await expect(failure).rejects.toMatchObject({ status: 401, message: 'Email ou mot de passe incorrect' })
  })

  it('throws the fallback message when the error has no JSON body', async () => {
    stubFetch(new Response('Bad gateway', { status: 502 }))

    await expect(apiFetch('/api/genres', { method: 'GET' })).rejects.toMatchObject({ status: 502, message: 'Erreur réseau' })
  })
})
