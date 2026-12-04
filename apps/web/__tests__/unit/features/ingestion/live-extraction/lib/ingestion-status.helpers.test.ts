import { describe, expect, it } from 'vitest'
import {
  extractionStateLabel,
  formatCount,
  isBusy,
  phaseLabel,
  pollsClosely,
  progressPercent,
  queueSizeLabel,
} from '@/features/ingestion/live-extraction/lib/ingestion-status.helpers'
import type { ActiveImport, IngestionStatusResponse } from '@/lib/api/schema'

const RUNNING: ActiveImport = {
  slug: 'shadow-slave',
  title: 'Shadow Slave',
  phase: 'downloading',
  done: 10,
  total: 40,
  skipped: 0,
  startedAt: '2026-12-04T12:00:00Z',
}
const IDLE: IngestionStatusResponse = { active: null, queue: [] }
const QUEUED: IngestionStatusResponse = { active: null, queue: [{ slug: 'lord-of-mysteries', queuedAt: '2026-12-04T12:01:00Z' }] }

describe('ingestion status helpers', () => {
  it('tells a running, a queued and an idle ingestion apart', () => {
    expect(isBusy({ active: RUNNING, queue: [] })).toBe(true)
    expect(isBusy(QUEUED)).toBe(true)
    expect(isBusy(IDLE)).toBe(false)
    expect(isBusy(undefined)).toBe(false)
    expect(extractionStateLabel({ active: RUNNING, queue: [] })).toBe('ACTIF')
    expect(extractionStateLabel(QUEUED)).toBe('EN FILE')
    expect(extractionStateLabel(undefined)).toBe('AU REPOS')
  })

  it('polls closely while an import runs or waits, and slowly when idle or after a failure', () => {
    expect(pollsClosely({ status: 'success', data: QUEUED })).toBe(true)
    expect(pollsClosely({ status: 'success', data: IDLE })).toBe(false)
    expect(pollsClosely({ status: 'pending', data: undefined })).toBe(false)
    expect(pollsClosely({ status: 'error', data: QUEUED })).toBe(false)
  })

  it('names the size of the queue in French', () => {
    expect(queueSizeLabel(0)).toBe('Vide')
    expect(queueSizeLabel(1)).toBe('1 titre')
    expect(queueSizeLabel(3)).toBe('3 titres')
  })

  it('labels the known phases and shows an unknown one as the API wrote it', () => {
    expect(phaseLabel('fetching-detail')).toBe('Lecture des métadonnées')
    expect(phaseLabel('finishing')).toBe('Finalisation')
    expect(phaseLabel('verifying')).toBe('verifying')
  })

  it('rounds the progress, caps it at a hundred and leaves it unknown without a total', () => {
    expect(progressPercent(1, 3)).toBe(33)
    expect(progressPercent(45, 40)).toBe(100)
    expect(progressPercent(5, 0)).toBeNull()
  })

  it('groups the digits of a chapter count the French way', () => {
    expect(formatCount(1234).replace(/\s/g, ' ')).toBe('1 234')
  })
})
