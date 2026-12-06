import { screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ContinueShelf } from '@/modules/reading-progress'
import { novel } from '../../../../../support/library-fixtures'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi } from '../../../../../support/stub-api'

// Reader navigation is independent of the carousel's browser layout measurements.
vi.mock('embla-carousel-react', () => ({ default: () => [undefined, undefined] }))

const resume = {
  mode: 'RESUME',
  target: { chapterId: 11, chapterNumber: 7, scrollPosition: 42 },
  lastFinished: null,
  totalChapters: 10,
  readChapters: 6,
}

afterEach(() => vi.unstubAllGlobals())

describe('ContinueShelf', () => {
  it('opens the actual chapter and displays the saved position', async () => {
    stubApi({ 'GET /api/progress/resume': [{ novel: novel(2, 'Emma'), resume, lastOpenedAt: '2026-01-03T00:00:00Z' }] })
    renderWithClient(<ContinueShelf scope='LIBRARY' />)
    const link = await screen.findByRole('link', { name: /Emma/ })

    expect(link).toHaveAttribute('href', '/novels/2/chapters/11')
    expect(link).toHaveTextContent('Ch. 7 · 42 %')
  })
  it('opens the detail for a finished novel and keeps history accessible', async () => {
    stubApi({
      'GET /api/progress/resume': (url) =>
        url.searchParams.get('scope') === 'ALL_READINGS'
          ? [{ novel: novel(2, 'Emma'), resume: { ...resume, mode: 'REREAD' }, lastOpenedAt: '2026-01-03T00:00:00Z' }]
          : [],
    })
    renderWithClient(<ContinueShelf scope='ALL_READINGS' />)
    expect(await screen.findByRole('link', { name: /Emma/ })).toHaveAttribute('href', '/novels/2')
    expect(screen.getByText('À jour')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Historique' })).toHaveAttribute('href', '/historique')
  })
})
