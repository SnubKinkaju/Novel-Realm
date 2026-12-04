import { act, renderHook } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { DEFAULT_READER_PREFERENCES, READER_THEMES } from '@/modules/preferences/constants/reader.constants'
import { useReaderPreferences } from '@/modules/preferences/hooks/use-reader-preferences'
import { clearReaderPrefs, storeReaderPrefs } from '@/modules/preferences/state/reader-preferences.storage'

afterEach(() => {
  localStorage.clear()
})

describe('useReaderPreferences', () => {
  it('uses the defaults and the theme colours on a device that stores nothing', () => {
    const { result } = renderHook(() => useReaderPreferences())

    expect(result.current.preferences).toEqual(DEFAULT_READER_PREFERENCES)
    expect(result.current.customized).toBe(false)
    expect(result.current.foreground).toBe(READER_THEMES.sombre.fg)
    expect(result.current.background).toBe(READER_THEMES.sombre.bg)
  })

  it('follows the stored settings as they change, picked colours over the theme', () => {
    const { result } = renderHook(() => useReaderPreferences())

    act(() => {
      storeReaderPrefs({ themeId: 'sepia', bg: '#000001' })
    })

    expect(result.current.customized).toBe(true)
    expect(result.current.foreground).toBe(READER_THEMES.sepia.fg)
    expect(result.current.background).toBe('#000001')

    act(() => {
      clearReaderPrefs()
    })

    expect(result.current.preferences).toEqual(DEFAULT_READER_PREFERENCES)
  })

  it('keeps the same settings object while nothing changes', () => {
    const { result, rerender } = renderHook(() => useReaderPreferences())
    const first = result.current

    rerender()

    expect(result.current).toBe(first)
  })
})
