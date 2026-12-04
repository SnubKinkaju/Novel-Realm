import { readOptions } from '@/lib/api/api.query'

export const progressQueries = {
  /** The progress of the signed-in reader on each chapter of a novel they opened. */
  ofNovel: (novelId: number) => readOptions('/api/progress/novels/{novelId}', { path: { novelId } }),
  /** For each novel the reader started, how many chapters it has and how many they read. */
  summary: readOptions('/api/progress/summary'),
}
