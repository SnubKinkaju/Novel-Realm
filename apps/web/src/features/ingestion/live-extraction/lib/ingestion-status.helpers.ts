import type { IngestionStatusResponse } from '@/lib/api/schema'
import { PHASE_LABELS } from '../constants/live-extraction.constants'

const COUNT_FORMAT = new Intl.NumberFormat('fr-FR')
const FULL_PERCENT = 100

/** An import runs or waits in the queue. */
export function isBusy(status: IngestionStatusResponse | undefined): boolean {
  return status !== undefined && (status.active !== null || status.queue.length > 0)
}

/** What the status read last left: closely followed while something moves, slowly while idle or after a failure. */
export function pollsClosely(read: { status: 'pending' | 'error' | 'success'; data: IngestionStatusResponse | undefined }): boolean {
  return read.status !== 'error' && isBusy(read.data)
}

export function extractionStateLabel(status: IngestionStatusResponse | undefined): string {
  if (status?.active != null) return 'ACTIF'

  return isBusy(status) ? 'EN FILE' : 'AU REPOS'
}

/** « Vide », « 1 titre », « 3 titres ». */
export function queueSizeLabel(size: number): string {
  if (size === 0) return 'Vide'

  return size > 1 ? `${String(size)} titres` : '1 titre'
}

/** The label of a phase, or the phase itself when the API reports one this page does not know. */
export function phaseLabel(phase: string): string {
  return PHASE_LABELS[phase] ?? phase
}

/** The share of the chapters downloaded, or null while the total is still unknown. */
export function progressPercent(done: number, total: number): number | null {
  if (total <= 0) return null

  return Math.min(FULL_PERCENT, Math.round((done / total) * FULL_PERCENT))
}

export function formatCount(count: number): string {
  return COUNT_FORMAT.format(count)
}
