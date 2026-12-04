import { readStored, writeStored } from '@/lib/storage/browser-storage'
import { ACCENTS, DEFAULT_ACCENT } from '../constants/accent.constants'
import type { AccentId } from '../types/preferences.types'

const STORAGE_KEY = 'app-accent'
const STYLE_ID = 'accent-vars'

/**
 * Applies an accent to the document without remembering it. The override is a stylesheet appended after the build's,
 * so it wins over the `:root` and `.dark` values of the tokens, and every `bg-primary` or `ring` follows.
 */
function applyAccent(id: AccentId): void {
  const existing = document.getElementById(STYLE_ID)
  const accent = ACCENTS.find((candidate) => candidate.id === id)

  if (id === DEFAULT_ACCENT || accent === undefined) {
    existing?.remove()

    return
  }

  const variables = `--primary:${accent.primary};--primary-active:${accent.active};--primary-foreground:${accent.foreground};--ring:${accent.primary};`
  const style = existing ?? document.createElement('style')

  style.id = STYLE_ID
  style.textContent = `:root{${variables}}.dark{${variables}}`

  if (existing === null) document.head.appendChild(style)
}

export const ACCENT_CHANGE_EVENT = 'nr-accent-change'

export function isAccentId(value: unknown): value is AccentId {
  return typeof value === 'string' && ACCENTS.some((accent) => accent.id === value)
}

/** The accent this device remembers, or the default one. */
export function getStoredAccent(): AccentId {
  const stored = readStored(STORAGE_KEY)

  return isAccentId(stored) ? stored : DEFAULT_ACCENT
}

/** Remembers the accent, applies it, and tells the components that read it. */
export function setAccent(id: AccentId): void {
  writeStored(STORAGE_KEY, id)
  applyAccent(id)
  window.dispatchEvent(new Event(ACCENT_CHANGE_EVENT))
}

/** Applies the remembered accent: before the first render, so that the page never flashes the default one. */
export function applyStoredAccent(): void {
  applyAccent(getStoredAccent())
}
