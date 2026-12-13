import { describe, expect, it } from 'vitest'
import { launchErrorMessage, launchOutcome } from '@/features/ingestion/import/lib/launch-outcome.helpers'
import { ApiError } from '@/lib/api/api.error'

const JOB = {
  accepted: true,
  code: 'IMPORT_QUEUED',
  source: 'chikari',
  target: 'shadow-slave',
  message: 'Import de shadow-slave mis en file.',
}

describe('launch outcome helpers', () => {
  it('words a refusal and an unavailable source itself, and keeps the message of any other failure', () => {
    expect(launchErrorMessage(new ApiError(403, 'Forbidden'))).toBe("Accès refusé : ton compte n'est pas administrateur.")
    expect(launchErrorMessage(new ApiError(503, 'Queue full'))).toBe("La source d'ingestion est injoignable pour le moment.")
    expect(launchErrorMessage(new ApiError(400, 'Slug invalide'))).toBe('Slug invalide')
    expect(launchErrorMessage(new TypeError('Failed to fetch'))).toBe('Failed to fetch')
  })

  it('reports the confirmation of the API, the failure, or nothing yet', () => {
    expect(launchOutcome(JOB, null)).toEqual({ succeeded: true, message: JOB.message })
    expect(launchOutcome(undefined, new ApiError(400, 'Slug invalide'))).toEqual({ succeeded: false, message: 'Slug invalide' })
    expect(launchOutcome(undefined, null)).toBeNull()
  })
})
