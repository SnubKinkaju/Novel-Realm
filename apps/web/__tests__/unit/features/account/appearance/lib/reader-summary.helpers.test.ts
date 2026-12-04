import { describe, expect, it } from 'vitest'
import { readerSummaryOf } from '@/features/account/appearance/lib/reader-summary.helpers'
import type { ReaderPreferences } from '@/modules/preferences'

const PREFERENCES: ReaderPreferences = {
  themeId: 'sepia',
  fg: null,
  bg: null,
  fontId: 'serif',
  fontSize: 19,
  lineHeight: 1.7,
  paragraphGap: 1.1,
  fontWeight: 400,
  justify: false,
  widthId: 'wide',
  focusMode: false,
}

describe('readerSummaryOf', () => {
  it('names each setting as the reader shows it', () => {
    expect(readerSummaryOf(PREFERENCES).map(({ label, value }) => `${label}: ${value}`)).toEqual([
      'Thème: Sépia',
      'Police: Serif',
      'Taille: 19 px',
      'Interligne: 1.7',
      'Largeur: Large',
      'Alignement: Gauche',
    ])
  })

  it('gives the line height one decimal, and names justified text', () => {
    const summary = readerSummaryOf({ ...PREFERENCES, lineHeight: 2, justify: true })

    expect(summary.find(({ label }) => label === 'Interligne')?.value).toBe('2.0')
    expect(summary.find(({ label }) => label === 'Alignement')?.value).toBe('Justifié')
  })
})
