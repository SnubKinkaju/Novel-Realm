import { vi } from 'vitest'

/** A request the stubbed API received, as `METHOD /path` with its JSON body. */
interface ReceivedRequest {
  route: string
  body: unknown
}

function routeOf(input: RequestInfo | URL, init: RequestInit | undefined): string {
  const url = new URL(input instanceof Request ? input.url : String(input))

  return `${init?.method ?? 'GET'} ${url.pathname}`
}

/** An answer of the stubbed API: a JSON body, null for a 204, or a function computing either at each request. */
type Answer = object | null | ((url: URL) => object | null)

export type StubAnswers = Record<string, Answer>

function isComputed(answer: Answer): answer is (url: URL) => object | null {
  return typeof answer === 'function'
}

function respond(answer: Answer, url: URL): Response {
  const body = isComputed(answer) ? answer(url) : answer

  if (body instanceof Response) return body.clone()

  return body === null ? new Response(null, { status: 204 }) : Response.json(body)
}

/**
 * Stubs fetch with the API's answers by `METHOD /path`, its origin ignored. A route without an answer gets a 404, so
 * that a test notices a request it did not expect.
 */
export function stubApi(answers: StubAnswers) {
  const fetchMock = vi.fn<typeof fetch>().mockImplementation((input, init) => {
    const route = routeOf(input, init)

    if (!(route in answers)) return Promise.resolve(Response.json({ message: `No answer for ${route}` }, { status: 404 }))

    return Promise.resolve(respond(answers[route] ?? null, new URL(input instanceof Request ? input.url : String(input))))
  })

  vi.stubGlobal('fetch', fetchMock)

  return fetchMock
}

/** The requests that changed something, in their order. */
export function writesOf(fetchMock: ReturnType<typeof stubApi>): ReceivedRequest[] {
  return fetchMock.mock.calls
    .map(([input, init]) => ({
      route: routeOf(input, init),
      body: typeof init?.body === 'string' ? (JSON.parse(init.body) as unknown) : undefined,
    }))
    .filter(({ route }) => !route.startsWith('GET '))
}
