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
let readerReset = false

// The account merges what it receives into what it holds, so that the keys another client wrote stay: a reset sends
// the reader as null to remove it, where a device without reader settings sends nothing and leaves the account's.
function buildPreferences(): AppPreferences {
  const reader = getStoredReaderPrefs()

  if (reader !== null) return { accent: getStoredAccent(), reader }

  return readerReset ? { accent: getStoredAccent(), reader: null } : { accent: getStoredAccent() }
}

/** Pushes this device's preferences to the account, best effort: offline or signed out, the next change retries. */
export function schedulePreferencesSync(delayMs = SYNC_DELAY_MS): void {
  clearTimeout(syncTimer)
  syncTimer = setTimeout(() => {
    const preferences = buildPreferences()

    readerReset = false
    call('patch', '/api/users/me', { body: { preferences: { ...preferences } } }).catch(() => undefined)
  }, delayMs)
}

/** Resets the reader's settings, on the device and in the account. */
export function resetReaderPreferences(): void {
  clearReaderPrefs()
  readerReset = true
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
