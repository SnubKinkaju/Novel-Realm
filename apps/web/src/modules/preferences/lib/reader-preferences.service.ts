import { DEFAULT_READER_PREFERENCES } from '../constants/reader.constants'
import { getStoredReaderPrefs, storeReaderPrefs } from '../state/reader-preferences.storage'
import type { ReaderPreferences, ReaderThemeId } from '../types/preferences.types'
import { schedulePreferencesSync } from './preferences-sync.service'
import { parseReaderPreferences } from './reader-preferences.schema'

// Each change starts from what the device holds now rather than from a rendered copy: a slider fires several changes
// before the page renders again.
function saveReaderPreferences(change: Partial<ReaderPreferences>): void {
  storeReaderPrefs({ ...parseReaderPreferences(getStoredReaderPrefs()), ...change })
  schedulePreferencesSync()
}

/** Changes one setting of the reader, on the device at once and in the account a moment later. */
export function updateReaderPreference<K extends keyof ReaderPreferences>(key: K, value: ReaderPreferences[K]): void {
  saveReaderPreferences({ [key]: value })
}

/** Picks a theme, and forgets the colours picked over the previous one. */
export function selectReaderTheme(themeId: ReaderThemeId): void {
  saveReaderPreferences({ themeId, fg: null, bg: null })
}

/** Writes the default settings, from the reader's own panel. */
export function restoreDefaultReaderPreferences(): void {
  saveReaderPreferences(DEFAULT_READER_PREFERENCES)
}
