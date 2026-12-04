import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DEFAULT_READER_PREFERENCES } from '@/modules/preferences/constants/reader.constants'
import {
  restoreDefaultReaderPreferences,
  selectReaderTheme,
  updateReaderPreference,
} from '@/modules/preferences/lib/reader-preferences.service'

const READER = 'reader-prefs'

const stored = (): unknown => JSON.parse(localStorage.getItem(READER) ?? 'null')

beforeEach(() => {
  vi.useFakeTimers()
  vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({})))
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
  localStorage.clear()
})

describe('reader preferences service', () => {
  it('stores a changed setting beside the others and copies them to the account once the burst is over', async () => {
    updateReaderPreference('fontSize', 21)
    updateReaderPreference('justify', true)

    expect(stored()).toEqual({ ...DEFAULT_READER_PREFERENCES, fontSize: 21, justify: true })
    expect(fetch).not.toHaveBeenCalled()
    await vi.runAllTimersAsync()
    expect(fetch).toHaveBeenCalledOnce()
  })

  it('forgets the picked colours when a theme is chosen', () => {
    updateReaderPreference('fg', '#ff0000')
    selectReaderTheme('sepia')

    expect(stored()).toMatchObject({ themeId: 'sepia', fg: null, bg: null })
  })

  it('writes the default settings from the reader', () => {
    updateReaderPreference('fontSize', 28)
    restoreDefaultReaderPreferences()

    expect(stored()).toEqual(DEFAULT_READER_PREFERENCES)
  })

  it('notifies the screens that read the settings', () => {
    const listener = vi.fn()

    window.addEventListener('nr-reader-preferences-change', listener)
    updateReaderPreference('focusMode', true)
    window.removeEventListener('nr-reader-preferences-change', listener)

    expect(listener).toHaveBeenCalledOnce()
  })
})
