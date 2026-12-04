import { describe, expect, it } from 'vitest'
import {
  DEFAULT_READER_PREFERENCES,
  READER_FONT_IDS,
  READER_FONTS,
  READER_THEME_IDS,
  READER_THEMES,
  READER_WIDTH_IDS,
  READER_WIDTHS,
} from '@/modules/preferences/constants/reader.constants'
import { parseReaderPreferences } from '@/modules/preferences/lib/reader-preferences.schema'

describe('reader preferences schema', () => {
  it('reads the defaults when the device stores nothing usable', () => {
    expect(parseReaderPreferences(null)).toEqual(DEFAULT_READER_PREFERENCES)
    expect(parseReaderPreferences(42)).toEqual(DEFAULT_READER_PREFERENCES)
  })

  it('completes settings written by an older version with the defaults', () => {
    expect(parseReaderPreferences({ fontSize: 22, themeId: 'sepia' })).toEqual({
      ...DEFAULT_READER_PREFERENCES,
      fontSize: 22,
      themeId: 'sepia',
    })
  })

  it('replaces only the settings it cannot read', () => {
    const parsed = parseReaderPreferences({ themeId: 'neon', fontSize: 'big', justify: true, fg: '#123456' })

    expect(parsed).toEqual({ ...DEFAULT_READER_PREFERENCES, justify: true, fg: '#123456' })
  })

  it('accepts every id the settings offer', () => {
    expect([...READER_THEME_IDS].sort()).toEqual(Object.keys(READER_THEMES).sort())
    expect([...READER_FONT_IDS].sort()).toEqual(Object.keys(READER_FONTS).sort())
    expect([...READER_WIDTH_IDS].sort()).toEqual(Object.keys(READER_WIDTHS).sort())
  })
})
