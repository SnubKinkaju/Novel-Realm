import { useQuery } from '@tanstack/react-query'
import type { IngestionStatusResponse } from '@/lib/api/schema'
import { ingestionStatusQuery } from './ingestion.queries'

/** The last status of the ingestion the API answered, undefined until its first answer. */
export function useIngestionStatus(): IngestionStatusResponse | undefined {
  return useQuery(ingestionStatusQuery()).data
}
