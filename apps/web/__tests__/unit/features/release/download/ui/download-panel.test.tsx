import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { DownloadPanel } from '@/features/release/download/ui/download-panel'
import type { LatestReleaseResponse } from '@/lib/api/schema'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi } from '../../../../../support/stub-api'

const RELEASE: LatestReleaseResponse = {
  version: '1.8.0',
  apkUrl: 'https://github.com/novel-realm/Novel-Realm/releases/download/v1.8.0/novel-realm-1.8.0.apk',
  notesUrl: 'https://github.com/novel-realm/Novel-Realm/releases/tag/v1.8.0',
  minimumVersion: null,
}

const NO_RELEASE: LatestReleaseResponse = { version: null, apkUrl: null, notesUrl: null, minimumVersion: null }

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('DownloadPanel', () => {
  it('links the APK and the notes of the release the server offers', async () => {
    stubApi({ 'GET /api/releases/latest': RELEASE })

    renderWithClient(<DownloadPanel />)

    expect(await screen.findByRole('link', { name: 'Télécharger la version 1.8.0' })).toHaveAttribute('href', RELEASE.apkUrl)
    expect(screen.getByRole('link', { name: 'Notes de version' })).toHaveAttribute('href', RELEASE.notesUrl)
  })

  it('says that no release is published when the server runs none', async () => {
    stubApi({ 'GET /api/releases/latest': NO_RELEASE })

    renderWithClient(<DownloadPanel />)

    expect(await screen.findByText("Aucune version de l'app n'est publiée sur ce serveur.")).toBeInTheDocument()
    expect(screen.queryByRole('link')).not.toBeInTheDocument()
  })

  it('offers to try again when the release cannot be read, and shows it once the server answers', async () => {
    stubApi({})

    renderWithClient(<DownloadPanel />)
    await screen.findByRole('alert')
    stubApi({ 'GET /api/releases/latest': RELEASE })
    await userEvent.click(screen.getByRole('button', { name: 'Réessayer' }))

    expect(await screen.findByRole('link', { name: 'Télécharger la version 1.8.0' })).toBeInTheDocument()
  })
})
