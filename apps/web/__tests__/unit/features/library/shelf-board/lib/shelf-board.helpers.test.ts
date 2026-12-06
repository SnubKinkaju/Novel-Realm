import { describe, expect, it } from 'vitest'
import { remainingByNovel, statusCounts } from '@/features/library/shelf-board/lib/shelf-board.helpers'
import { filed, novel } from '../../../../../support/library-fixtures'

describe('library counters', () => {
  it('uses the server total even when the current page is empty', () => {
    const counts = statusCounts({
      items: { content: [], page: 1, size: 30, totalElements: 0, totalPages: 0 },
      scopeTotal: 14,
      statusCounts: { READING: 9 },
    })

    expect(counts.get('READING')).toBe(9)
    expect(counts.get('PAUSED')).toBe(0)
  })
  it('distinguishes never opened novels from novels without chapters', () => {
    const first = filed(novel(2, 'Emma'))
    const second = { ...filed(novel(3, 'Dune')), totalChapters: 0 }

    expect(remainingByNovel([first, second])).toEqual(
      new Map([
        [2, 6],
        [3, 0],
      ]),
    )
  })
})
