import { describe, expect, it } from 'vitest'
import { countByStatus, shelfItems, sortItems } from '@/features/library/shelf-board/lib/shelf-board.helpers'
import { entry, novel } from '../../../../../support/library-fixtures'

const DUNE = novel(1, 'Dune', 'Frank Herbert')
const EMMA = novel(2, 'Émma', 'Jane Austen')
const BEOWULF = novel(3, 'Beowulf', 'Unknown')
const ENTRIES = [entry(DUNE, 'READING', '2026-03-01T00:00:00Z'), entry(EMMA, 'COMPLETED', '2026-01-01T00:00:00Z')]

describe('shelfItems', () => {
  it('keeps the novels whose title or author holds the search, whatever its case and margins', () => {
    const titles = shelfItems([DUNE, EMMA, BEOWULF], ENTRIES, '  AUSTEN ').map((item) => item.novel.title)

    expect(titles).toEqual(['Émma'])
  })

  it('gives each novel its library entry, and nothing to a novel the reader does not follow', () => {
    const [dune, beowulf] = shelfItems([DUNE, BEOWULF], ENTRIES, '')

    expect(dune).toEqual({ novel: DUNE, status: 'READING', addedAt: '2026-03-01T00:00:00Z' })
    expect(beowulf).toEqual({ novel: BEOWULF, status: undefined, addedAt: undefined })
  })
})

describe('countByStatus', () => {
  it('counts the items of each reading status, leaving out those without one', () => {
    const counts = countByStatus(shelfItems([DUNE, EMMA, BEOWULF], [...ENTRIES, entry(BEOWULF, 'READING')], ''))

    expect(counts).toEqual(
      new Map([
        ['READING', 2],
        ['COMPLETED', 1],
      ]),
    )
  })
})

describe('sortItems', () => {
  const items = shelfItems([EMMA, BEOWULF, DUNE], ENTRIES, '')
  const titlesOf = (sorted: ReturnType<typeof sortItems>) => sorted.map((item) => item.novel.title)

  it('puts the latest additions first, then the titles in French order', () => {
    expect(titlesOf(sortItems(items, 'recent', new Map()))).toEqual(['Dune', 'Émma', 'Beowulf'])
  })

  it('sorts by title, accents not splitting them', () => {
    expect(titlesOf(sortItems(items, 'title', new Map()))).toEqual(['Beowulf', 'Dune', 'Émma'])
  })

  it('puts the novels with most chapters left first, ties by title', () => {
    const remaining = new Map([
      [EMMA.id, 2],
      [BEOWULF.id, 9],
    ])

    expect(titlesOf(sortItems(items, 'unread', remaining))).toEqual(['Beowulf', 'Émma', 'Dune'])
  })

  it('leaves the items it sorts untouched', () => {
    const before = titlesOf(items)

    sortItems(items, 'title', new Map())

    expect(titlesOf(items)).toEqual(before)
  })
})
