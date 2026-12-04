import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { IngestionPanel } from '@/features/ingestion/import'
import { renderWithClient } from '../../../../../support/render-with-client'

const QUEUED = { accepted: true, source: 'chikari', target: 'shadow-slave', message: 'Import de shadow-slave mis en file.' }

function routeOf(input: RequestInfo | URL, init: RequestInit | undefined): string {
  return `${init?.method ?? 'GET'} ${new URL(input instanceof Request ? input.url : String(input)).pathname}`
}

// The sync answers 503, which the stub of the support folder cannot express.
function stubIngestionApi() {
  const fetchMock = vi.fn<typeof fetch>((input, init) => {
    const route = routeOf(input, init)

    if (route === 'POST /api/admin/ingestion/novels/shadow-slave') return Promise.resolve(Response.json(QUEUED, { status: 202 }))

    if (route === 'POST /api/admin/ingestion/sync') return Promise.resolve(Response.json({ message: 'Down' }, { status: 503 }))

    return Promise.resolve(Response.json({ active: null, queue: [] }))
  })

  vi.stubGlobal('fetch', fetchMock)

  return fetchMock
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('IngestionPanel', () => {
  it('imports the trimmed slug, shows the confirmation of the API and empties the field', async () => {
    const fetchMock = stubIngestionApi()
    const user = userEvent.setup()

    renderWithClient(<IngestionPanel />)
    const field = screen.getByLabelText('Importer un titre')

    expect(screen.getByRole('button', { name: 'Importer' })).toBeDisabled()
    await user.type(field, '  shadow-slave ')
    await user.click(screen.getByRole('button', { name: 'Importer' }))

    expect(await screen.findByRole('status')).toHaveTextContent(QUEUED.message)
    expect(field).toHaveValue('')
    expect(fetchMock.mock.calls.map(([input, init]) => routeOf(input, init))).toContain('POST /api/admin/ingestion/novels/shadow-slave')
  })

  it('says the source is unavailable when the synchronisation is refused with a 503', async () => {
    stubIngestionApi()
    const user = userEvent.setup()

    renderWithClient(<IngestionPanel />)
    await user.click(screen.getByRole('button', { name: 'Lancer une synchronisation' }))

    expect(await screen.findByRole('status')).toHaveTextContent("La source d'ingestion est injoignable pour le moment.")
  })
})
