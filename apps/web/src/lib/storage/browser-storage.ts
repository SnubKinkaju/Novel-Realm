// localStorage refuses in private browsing and when the quota is full: the device then keeps nothing, and every read
// falls back to its default.

export function readStored(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

/** The JSON stored under a key, or null when there is none or it does not parse. */
export function readStoredJson(key: string): unknown {
  const raw = readStored(key)

  if (raw === null || raw === '') return null

  try {
    return JSON.parse(raw) as unknown
  } catch {
    return null
  }
}

export function writeStored(key: string, value: string): void {
  try {
    localStorage.setItem(key, value)
  } catch {
    // Nothing is kept: the value lives as long as the page.
  }
}

export function removeStored(key: string): void {
  try {
    localStorage.removeItem(key)
  } catch {
    // Nothing was kept either.
  }
}
