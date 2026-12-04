import { describe, expect, it } from 'vitest'
import { novelChaptersQuery, novelQuery } from '@/lib/queries/novels.queries'

describe('novel queries', () => {
  it('key a novel and its chapters by their operation and the novel', () => {
    expect(novelQuery(7).queryKey).toEqual(['api', 'get', '/api/novels/{id}', { path: { id: 7 } }])
    expect(novelChaptersQuery(7).queryKey).toEqual(['api', 'get', '/api/chapters/novel/{novelId}', { path: { novelId: 7 } }])
  })
})
