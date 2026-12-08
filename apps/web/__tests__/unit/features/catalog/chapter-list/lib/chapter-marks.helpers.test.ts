import { describe, expect, it } from 'vitest'
import {
  readFailure,
  readNotice,
  selectionRequest,
  upToLabel,
  upToQuestion,
  upToRequest,
} from '@/features/catalog/chapter-list/lib/chapter-marks.helpers'

const chapterOf = (number: number, id = number * 10) => ({
  id,
  novelId: 1,
  chapterNumber: number,
  title: '',
  createdAt: '2026-01-01T00:00:00Z',
})
const THIRD = chapterOf(3)
const CHAPTERS = [THIRD, chapterOf(1), chapterOf(2), chapterOf(4)]
const READ_SECOND = new Map([[20, { read: true, scrollPosition: 100 }]])

const numbered = (number: number) => chapterOf(number, number)
const LAST_OF_MANY = numbered(20)
const MANY = [...Array.from({ length: 19 }, (_, index) => numbered(index + 1)), LAST_OF_MANY]

describe('upToRequest', () => {
  it('takes every chapter up to the target included, by number, and only those not read', () => {
    const request = upToRequest(CHAPTERS, THIRD, new Set([10, 20, 30, 40]), READ_SECOND)

    expect(request).toEqual({ ids: [10, 30], numbers: [1, 3], read: true, question: null })
  })

  it('asks when the filters hide some of it, or when it reaches many chapters', () => {
    expect(upToRequest(CHAPTERS, THIRD, new Set([30]), new Map()).question).toBe(
      "Marquer comme lus les 3 chapitres jusqu'au chapitre 3 inclus ? 2 d'entre eux sont masqués par les filtres.",
    )
    expect(upToRequest(MANY, LAST_OF_MANY, new Set(MANY.map((chapter) => chapter.id)), new Map()).question).toBe(
      "Marquer comme lus les 20 chapitres jusqu'au chapitre 20 inclus ?",
    )
  })
})

describe('selectionRequest', () => {
  it('keeps the selected chapters shown whose state changes', () => {
    const request = selectionRequest(CHAPTERS, new Set([10, 20, 99]), { read: true }, READ_SECOND)

    expect(request).toEqual({ ids: [10], numbers: [1], read: true, question: null })
  })

  it('asks before marking many chapters unread and says the position is kept', () => {
    const allRead = new Map(MANY.map((chapter) => [chapter.id, { read: true, scrollPosition: 30 }]))
    const request = selectionRequest(MANY, new Set(MANY.map((chapter) => chapter.id)), { read: false }, allRead)

    expect(request.question).toBe('Marquer ces 20 chapitres comme non lus ? La position enregistrée dans chacun est conservée.')
    expect(selectionRequest(MANY, new Set(MANY.map((chapter) => chapter.id)), { read: true }, new Map()).question).toBe(
      'Marquer ces 20 chapitres comme lus ?',
    )
  })
})

describe('the words of a mark', () => {
  it('say the chapter is included, as the app does', () => {
    expect(upToLabel(12)).toBe("Marquer lus jusqu'au chapitre 12 inclus")
  })

  it('count what changed, and name a refused chapter when it is alone', () => {
    expect(readNotice({ ids: [], numbers: [], read: true, question: null })).toBe('Ces chapitres étaient déjà lus')
    expect(readNotice({ ids: [1], numbers: [1], read: false, question: null })).toBe('1 chapitre marqué non lu')
    expect(readNotice({ ids: [1, 2], numbers: [1, 2], read: true, question: null })).toBe('2 chapitres marqués lus')
    expect(readFailure({ ids: [1], numbers: [7], read: true, question: null })).toBe("Le chapitre 7 n'a pas pu être marqué lu. Réessayez.")
    expect(readFailure({ ids: [1, 2], numbers: [7, 8], read: false, question: null })).toBe(
      "2 chapitres n'ont pas pu être marqués non lus. Réessayez.",
    )
  })

  it('ask nothing for a few chapters all shown', () => {
    expect(upToQuestion(3, 3, 0)).toBeNull()
    expect(upToQuestion(3, 3, 1)).toBe(
      "Marquer comme lus les 3 chapitres jusqu'au chapitre 3 inclus ? L'un d'eux est masqué par les filtres.",
    )
  })
})
