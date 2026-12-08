import { randomBytes } from 'node:crypto'
import type { APIRequestContext } from '@playwright/test'
import { z } from 'zod'

// The API of the development stack. The specs prepare their state through it, never through a mock: what they check
// is the site against the real API.
const API_URL = process.env.E2E_API_URL ?? 'http://localhost:8080'

const NOVEL_PAGE = z.object({ content: z.array(z.object({ id: z.number(), title: z.string(), author: z.string() })) })
const CHAPTERS = z.array(z.object({ id: z.number(), chapterNumber: z.number(), title: z.string() }))

export interface Account {
  pseudo: string
  email: string
  password: string
}

/** A novel of the stack's catalogue with its first chapter, which the specs browse, shelve, read and review. */
export interface CatalogNovel {
  id: number
  title: string
  author: string
  chapter: { id: number; title: string }
}

async function send(request: APIRequestContext, method: 'GET' | 'POST' | 'DELETE', path: string, data?: object): Promise<unknown> {
  const response = await request.fetch(API_URL + path, { method, ...(data === undefined ? {} : { data }) })

  if (!response.ok()) throw new Error(`${method} ${path} answered ${String(response.status())}: ${await response.text()}`)

  return response.status() === 204 ? null : response.json()
}

/** A fresh account, so that no spec depends on what another left behind. */
export function newAccount(): Account {
  const suffix = randomBytes(5).toString('hex')

  return { pseudo: `e2e${suffix}`, email: `e2e-${suffix}@example.test`, password: `Pw-${randomBytes(9).toString('hex')}` }
}

export async function register(request: APIRequestContext, account: Account): Promise<void> {
  await send(request, 'POST', '/api/auth/register', account)
}

/** Signs in through the API: the session cookie lands in the request's context, which the page shares. */
export async function signIn(request: APIRequestContext, account: Account): Promise<void> {
  await send(request, 'POST', '/api/auth/login', { email: account.email, password: account.password })
}

export async function deleteAccount(request: APIRequestContext): Promise<void> {
  await send(request, 'DELETE', '/api/users/me')
}

/** The first novel of the catalogue that has a titled chapter: the specs find its link by title. The stack's catalogue comes from ingestion, not from the specs. */
export async function catalogNovel(request: APIRequestContext): Promise<CatalogNovel> {
  const novels = NOVEL_PAGE.parse(await send(request, 'GET', '/api/novels?sort=recent&size=20')).content

  for (const novel of novels) {
    const chapter = CHAPTERS.parse(await send(request, 'GET', `/api/chapters/novel/${String(novel.id)}`)).find(
      (candidate) => candidate.title.trim() !== '',
    )

    if (chapter !== undefined) return { ...novel, chapter: { id: chapter.id, title: chapter.title } }
  }

  throw new Error(
    'The stack has no novel with a titled chapter: import one through the admin page, or apply __tests__/e2e/fixtures/catalogue.sql, before running the specs.',
  )
}
