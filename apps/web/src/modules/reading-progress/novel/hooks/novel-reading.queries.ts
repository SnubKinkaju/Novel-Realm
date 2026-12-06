import { readOptions } from '@/lib/api/api.query'

export const novelReadingQueries = {
  resume: (novelId: number) => readOptions('/api/progress/novels/{novelId}/resume', { path: { novelId } }),
  view: (novelId: number) => readOptions('/api/reading/novels/{novelId}/chapter-list', { path: { novelId } }),
}
