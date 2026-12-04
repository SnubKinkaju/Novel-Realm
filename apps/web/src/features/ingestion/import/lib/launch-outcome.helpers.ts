import { ApiError } from '@/lib/api/api.error'
import type { IngestionJobResponse } from '@/lib/api/schema'

const FORBIDDEN = 403
const SERVICE_UNAVAILABLE = 503

export interface LaunchOutcome {
  succeeded: boolean
  message: string
}

/** Why a launch failed: a refusal and an unavailable source in the page's own words, any other failure in the API's. */
export function launchErrorMessage(error: Error): string {
  if (error instanceof ApiError && error.status === FORBIDDEN) return "Accès refusé : ton compte n'est pas administrateur."

  if (error instanceof ApiError && error.status === SERVICE_UNAVAILABLE) return "La source d'ingestion est injoignable pour le moment."

  return error.message
}

/** The outcome of the last launch, or null before any and while one is pending. */
export function launchOutcome(data: IngestionJobResponse | undefined, error: Error | null): LaunchOutcome | null {
  if (data !== undefined) return { succeeded: true, message: data.message }

  return error === null ? null : { succeeded: false, message: launchErrorMessage(error) }
}
