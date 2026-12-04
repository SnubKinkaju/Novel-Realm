import { useQuery } from '@tanstack/react-query'
import { useCallback, useState } from 'react'
import { historyQueries, type HistorySort } from '@/modules/reading-progress'

/** The page of the history on screen, with its sort and its novel filter: changing either goes back to the first page. */
export function useHistoryBrowser() {
  const [sort, setSortState] = useState<HistorySort>('date')
  const [novelId, setNovelIdState] = useState<number | null>(null)
  const [page, setPage] = useState(0)
  const { data, error } = useQuery(historyQueries.page({ sort, novelId, page }))

  const setSort = useCallback((next: HistorySort) => {
    setSortState(next)
    setPage(0)
  }, [])

  const setNovelId = useCallback((next: number | null) => {
    setNovelIdState(next)
    setPage(0)
  }, [])

  return { data, error, sort, setSort, novelId, setNovelId, page, setPage }
}
