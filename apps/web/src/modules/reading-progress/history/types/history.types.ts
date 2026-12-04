export type HistorySort = 'date' | 'novel'

export interface HistoryCriteria {
  sort: HistorySort
  page: number
  /** Only this novel's chapters; every novel when null. */
  novelId?: number | null
}
