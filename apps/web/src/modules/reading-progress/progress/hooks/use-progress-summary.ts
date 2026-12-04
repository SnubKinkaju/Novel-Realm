import { useQuery } from '@tanstack/react-query'
import { toRemainingByNovel } from '../lib/progress.mappers'
import { progressQueries } from './progress.queries'

const NOTHING_REMAINING: ReadonlyMap<number, number> = new Map()

/** The chapters left to read in each novel the reader started, for the badges of the covers; empty until it loads. */
export function useProgressSummary(): { remainingByNovel: ReadonlyMap<number, number> } {
  const { data } = useQuery({ ...progressQueries.summary, select: toRemainingByNovel })

  return { remainingByNovel: data ?? NOTHING_REMAINING }
}
