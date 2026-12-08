import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { hydratePreferences, resetReaderPreferences, schedulePreferencesSync } from '@/modules/preferences/lib/preferences-sync.service'

const READER = 'reader-prefs'

beforeEach(() => {
  vi.useFakeTimers()
  vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({})))
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
  localStorage.clear()
  document.getElementById('accent-vars')?.remove()
})

const sentBodies = () =>
  vi.mocked(fetch).mock.calls.map(([, init]) => (typeof init?.body === 'string' ? (JSON.parse(init.body) as unknown) : null))

describe('preferences sync', () => {
  it('pushes the device preferences once the burst of changes is over', async () => {
    localStorage.setItem(READER, '{"fontSize":20}')
    schedulePreferencesSync()
    schedulePreferencesSync()
    await vi.runAllTimersAsync()

    expect(sentBodies()).toEqual([{ preferences: { accent: 'crimson', reader: { fontSize: 20 } } }])
  })

  it('clears the reader settings and removes them from the account once', async () => {
    localStorage.setItem(READER, '{"fontSize":20}')
    resetReaderPreferences()
    await vi.runAllTimersAsync()
    schedulePreferencesSync(0)
    await vi.runAllTimersAsync()

    expect(localStorage.getItem(READER)).toBeNull()
    expect(sentBodies()).toEqual([{ preferences: { accent: 'crimson', reader: null } }, { preferences: { accent: 'crimson' } }])
  })

  it('brings the account preferences onto the device', () => {
    hydratePreferences({ accent: 'amber', reader: { fontSize: 18 } })

    expect(localStorage.getItem('app-accent')).toBe('amber')
    expect(localStorage.getItem(READER)).toBe('{"fontSize":18}')
  })

  it('sends a first copy when the account holds none and the device has reader settings', async () => {
    localStorage.setItem(READER, '{"fontSize":20}')
    hydratePreferences(null)
    await vi.runAllTimersAsync()

    expect(sentBodies()).toHaveLength(1)
  })
})
