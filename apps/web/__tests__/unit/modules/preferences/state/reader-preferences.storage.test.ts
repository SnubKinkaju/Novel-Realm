import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  clearReaderPrefs,
  getStoredReaderPrefs,
  readStoredReaderPrefs,
  storeReaderPrefs,
} from '@/modules/preferences/state/reader-preferences.storage'

afterEach(() => {
  localStorage.clear()
})

describe('reader preferences storage', () => {
  it('stores the settings as JSON under the key the account copy reads', () => {
    storeReaderPrefs({ fontSize: 18 })

    expect(readStoredReaderPrefs()).toBe('{"fontSize":18}')
    expect(getStoredReaderPrefs()).toEqual({ fontSize: 18 })
  })

  it('reads nothing from a value that is not an object', () => {
    localStorage.setItem('reader-prefs', '"text"')
    expect(getStoredReaderPrefs()).toBeNull()
    localStorage.setItem('reader-prefs', '{broken')
    expect(getStoredReaderPrefs()).toBeNull()
  })

  it('tells the readers when the settings are stored or cleared', () => {
    const listener = vi.fn()

    window.addEventListener('nr-reader-preferences-change', listener)
    storeReaderPrefs({ fontSize: 18 })
    clearReaderPrefs()
    window.removeEventListener('nr-reader-preferences-change', listener)

    expect(listener).toHaveBeenCalledTimes(2)
    expect(readStoredReaderPrefs()).toBeNull()
  })
})
