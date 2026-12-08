import { describe, expect, it } from 'vitest'
import { adjacentChapterIds, chapterFailure, isEntityId } from '@/features/reading/reader/screen/lib/reader-chapter.helpers'
import { ApiError } from '@/lib/api/api.error'

const chapter = (id: number) => ({ id, chapterNumber: id, novelId: 7, createdAt: '2026-01-01T00:00:00Z', title: `Chapitre ${String(id)}` })

describe('reader chapter helpers', () => {
  it('accepts only positive whole ids from the address', () => {
    expect(isEntityId(3)).toBe(true)
    expect(isEntityId(Number.NaN)).toBe(false)
    expect(isEntityId(0)).toBe(false)
    expect(isEntityId(1.5)).toBe(false)
  })

  it('says a chapter is missing for a wrong address or a 404, and the API message otherwise', () => {
    expect(chapterFailure(Number.NaN, null)).toBe("Ce chapitre n'existe pas.")
    expect(chapterFailure(3, new ApiError(404, 'Not found'))).toBe("Ce chapitre n'existe pas.")
    expect(chapterFailure(3, new ApiError(500, 'Erreur serveur'))).toBe('Erreur serveur')
    expect(chapterFailure(3, null)).toBeNull()
  })

  it('finds the neighbours of a chapter in the novel', () => {
    const chapters = [chapter(1), chapter(2), chapter(3)]

    expect(adjacentChapterIds(chapters, 2)).toEqual({ previousId: 1, nextId: 3 })
    expect(adjacentChapterIds(chapters, 1)).toEqual({ previousId: null, nextId: 2 })
    expect(adjacentChapterIds(chapters, 9)).toEqual({ previousId: null, nextId: null })
    expect(adjacentChapterIds(undefined, 2)).toEqual({ previousId: null, nextId: null })
  })
})
