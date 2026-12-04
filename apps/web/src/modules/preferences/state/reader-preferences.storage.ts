import { readStored, readStoredJson, removeStored, writeStored } from '@/lib/storage/browser-storage'

const READER_PREFERENCES_KEY = 'reader-prefs'

export const READER_PREFERENCES_CHANGE_EVENT = 'nr-reader-preferences-change'

function notifyReaders(): void {
  window.dispatchEvent(new Event(READER_PREFERENCES_CHANGE_EVENT))
}

/** The stored text of the reader's settings, or null when this device has none: a string, so that it compares by value. */
export function readStoredReaderPrefs(): string | null {
  return readStored(READER_PREFERENCES_KEY)
}

/** The reader's settings stored on this device, or null when there are none. */
export function getStoredReaderPrefs(): Record<string, unknown> | null {
  const stored = readStoredJson(READER_PREFERENCES_KEY)

  return typeof stored === 'object' && stored !== null ? (stored as Record<string, unknown>) : null
}

export function storeReaderPrefs(settings: object): void {
  writeStored(READER_PREFERENCES_KEY, JSON.stringify(settings))
  notifyReaders()
}

export function clearReaderPrefs(): void {
  removeStored(READER_PREFERENCES_KEY)
  notifyReaders()
}
