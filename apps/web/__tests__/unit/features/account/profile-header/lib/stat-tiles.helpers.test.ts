import { describe, expect, it } from 'vitest'
import { statTilesOf } from '@/features/account/profile-header/lib/stat-tiles.helpers'

const STATS = {
  chaptersRead: 120,
  novelsFollowed: 8,
  novelsCompleted: 2,
  chaptersFavorited: 5,
  readingDays: 30,
  currentStreak: 4,
  longestStreak: 12,
}

describe('statTilesOf', () => {
  it('lists the six statistics in order, the streak in days', () => {
    expect(statTilesOf(STATS).map(({ label, value }) => `${label}: ${value}`)).toEqual([
      'Chapitres lus: 120',
      'Romans suivis: 8',
      'Terminés: 2',
      'Favoris: 5',
      'Jours de lecture: 30',
      'Série en cours: 4 j',
    ])
  })

  it('gives the record on the streak tile, singular for one day', () => {
    expect(statTilesOf(STATS).at(-1)?.title).toBe("Record : 12 jours d'affilée")
    expect(statTilesOf({ ...STATS, longestStreak: 1 }).at(-1)?.title).toBe("Record : 1 jour d'affilée")
  })
})
