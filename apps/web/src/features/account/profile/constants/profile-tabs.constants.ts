import type { ProfileTab, ProfileTabId } from '../types/profile.types'

// The ids are written in the URL (`?tab=compte`), so they stay French like the paths.
export const PROFILE_TAB_IDS = ['profil', 'citations', 'apparence', 'compte'] as const satisfies readonly ProfileTabId[]

export const PROFILE_TABS: readonly ProfileTab[] = [
  { id: 'profil', label: 'Profil' },
  { id: 'citations', label: 'Citations' },
  { id: 'apparence', label: 'Apparence' },
  { id: 'compte', label: 'Compte' },
]
