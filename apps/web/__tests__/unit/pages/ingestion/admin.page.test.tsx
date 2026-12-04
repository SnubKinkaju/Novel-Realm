import { screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { Component as AdminPage } from '@/pages/ingestion/admin.page'
import { renderWithClient } from '../../../support/render-with-client'
import { stubApi } from '../../../support/stub-api'

const STATUS = {
  active: {
    slug: 'shadow-slave',
    title: 'Shadow Slave',
    phase: 'downloading',
    done: 1200,
    total: 2400,
    skipped: 3,
    startedAt: new Date(Date.now() - 65_000).toISOString(),
  },
  queue: [
    { slug: 'lord-of-mysteries', queuedAt: '2026-12-04T12:01:00Z' },
    { slug: 'omniscient-reader', queuedAt: '2026-12-04T12:02:00Z' },
  ],
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('admin page', () => {
  it('shows the running import, its progress and the queue', async () => {
    stubApi({ 'GET /api/admin/ingestion/status': STATUS })

    renderWithClient(<AdminPage />)

    expect(await screen.findByText('Shadow Slave')).toBeInTheDocument()
    expect(screen.getByText('En cours')).toBeInTheDocument()
    expect(screen.getByText('2 titres')).toBeInTheDocument()
    expect(screen.getByText('ACTIF')).toBeInTheDocument()
    expect(screen.getByText('Téléchargement des chapitres')).toBeInTheDocument()
    expect(screen.getByText('50%')).toBeInTheDocument()
    expect(screen.getByText(/^1m \d+s$/)).toBeInTheDocument()
    expect(
      within(screen.getByRole('list'))
        .getAllByRole('listitem')
        .map((item) => item.textContent),
    ).toEqual(['lord-of-mysteriesen attente', 'omniscient-readeren attente'])
  })

  it('shows the idle state until an import starts', async () => {
    stubApi({ 'GET /api/admin/ingestion/status': { active: null, queue: [] } })

    renderWithClient(<AdminPage />)

    expect(await screen.findByText('Vide')).toBeInTheDocument()
    expect(screen.getByText('Au repos')).toBeInTheDocument()
    expect(screen.getByText('AU REPOS')).toBeInTheDocument()
    expect(screen.getByText('Aucune extraction en cours. Lance un import pour la voir apparaître ici.')).toBeInTheDocument()
  })
})
