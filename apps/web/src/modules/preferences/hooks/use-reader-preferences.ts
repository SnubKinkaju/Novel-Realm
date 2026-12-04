import { useMemo, useSyncExternalStore } from 'react'
import { READER_THEMES } from '../constants/reader.constants'
import { parseReaderPreferences } from '../lib/reader-preferences.schema'
import { getStoredReaderPrefs, READER_PREFERENCES_CHANGE_EVENT, readStoredReaderPrefs } from '../state/reader-preferences.storage'
import type { ReaderPreferences } from '../types/preferences.types'

interface ReaderPreferencesState {
  preferences: ReaderPreferences
  /** Whether this device stores settings of its own rather than using the defaults. */
  customized: boolean
  /** The colours the page uses: those the reader picked, otherwise the theme's. */
  foreground: string
  background: string
}

function subscribe(onChange: () => void): () => void {
  window.addEventListener(READER_PREFERENCES_CHANGE_EVENT, onChange)

  return () => {
    window.removeEventListener(READER_PREFERENCES_CHANGE_EVENT, onChange)
  }
}

const NOTHING_STORED = () => null

/** The reader's settings stored on this device, read again whenever they change. */
export function useReaderPreferences(): ReaderPreferencesState {
  const stored = useSyncExternalStore(subscribe, readStoredReaderPrefs, NOTHING_STORED)

  return useMemo(() => {
    const preferences = parseReaderPreferences(stored === null ? null : getStoredReaderPrefs())
    const theme = READER_THEMES[preferences.themeId]

    return {
      preferences,
      customized: stored !== null,
      foreground: preferences.fg ?? theme.fg,
      background: preferences.bg ?? theme.bg,
    }
  }, [stored])
}
