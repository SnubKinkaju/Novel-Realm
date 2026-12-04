import { call } from '@/lib/api/api.call'
import { getStoredAccent, isAccentId, setAccent } from '../state/accent.storage'
import { clearReaderPrefs, getStoredReaderPrefs, storeReaderPrefs } from '../state/reader-preferences.storage'
import type { AppPreferences } from '../types/preferences.types'

// The device's storage is the immediate truth and the account keeps a copy: signing in brings the copy back onto the
// device, and each change is pushed in the background, debounced because the reader's sliders fire in bursts.
const SYNC_DELAY_MS = 1500
const RESET_SYNC_DELAY_MS = 300
const FIRST_COPY_DELAY_MS = 500

let syncTimer: ReturnType<typeof setTimeout> | undefined

function buildPreferences(): AppPreferences {
  const reader = getStoredReaderPrefs()

  return reader === null ? { accent: getStoredAccent() } : { accent: getStoredAccent(), reader }
}

/** Pushes this device's preferences to the account, best effort: offline or signed out, the next change retries. */
export function schedulePreferencesSync(delayMs = SYNC_DELAY_MS): void {
  clearTimeout(syncTimer)
  syncTimer = setTimeout(() => {
    call('patch', '/api/users/me', { body: { preferences: { ...buildPreferences() } } }).catch(() => undefined)
  }, delayMs)
}

/** Resets the reader's settings, on the device and in the account. */
export function resetReaderPreferences(): void {
  clearReaderPrefs()
  schedulePreferencesSync(RESET_SYNC_DELAY_MS)
}

/**
 * Applies the account's preferences to this device, at sign-in and at start. When the account holds none yet and the
 * device has reader settings, a first copy goes to the account.
 */
export function hydratePreferences(preferences: unknown): void {
  if (typeof preferences !== 'object' || preferences === null) {
    if (getStoredReaderPrefs() !== null) schedulePreferencesSync(FIRST_COPY_DELAY_MS)

    return
  }

  const { reader, accent } = preferences as Partial<Record<keyof AppPreferences, unknown>>

  if (typeof reader === 'object' && reader !== null) storeReaderPrefs(reader)

  if (isAccentId(accent)) setAccent(accent)
}
