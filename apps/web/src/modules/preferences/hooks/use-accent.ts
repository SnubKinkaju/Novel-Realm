import { useSyncExternalStore } from 'react'
import { DEFAULT_ACCENT } from '../constants/accent.constants'
import { ACCENT_CHANGE_EVENT, getStoredAccent } from '../state/accent.storage'
import type { AccentId } from '../types/preferences.types'

function subscribe(onChange: () => void): () => void {
  window.addEventListener(ACCENT_CHANGE_EVENT, onChange)

  return () => {
    window.removeEventListener(ACCENT_CHANGE_EVENT, onChange)
  }
}

/** The current accent, re-read whenever it changes. */
export function useAccent(): AccentId {
  return useSyncExternalStore(subscribe, getStoredAccent, () => DEFAULT_ACCENT)
}
