import type { Accent, AccentId } from '../types/preferences.types'

// The values of the `--primary` family of tokens for each accent a reader may choose (docs/design/design-system.md).
export const ACCENTS: readonly Accent[] = [
  { id: 'crimson', label: 'Cramoisi', primary: '#f43f5e', active: '#e11d48', foreground: '#ffffff' },
  { id: 'ember', label: 'Braise', primary: '#f97316', active: '#ea580c', foreground: '#1c0f05' },
  { id: 'amber', label: 'Ambre', primary: '#f5b301', active: '#d99e00', foreground: '#201503' },
  { id: 'emerald', label: 'Émeraude', primary: '#10b981', active: '#059669', foreground: '#04211a' },
  { id: 'azure', label: 'Azur', primary: '#3b82f6', active: '#2563eb', foreground: '#ffffff' },
  { id: 'violet', label: 'Violet', primary: '#8b5cf6', active: '#7c3aed', foreground: '#ffffff' },
]

/** The accent of the built stylesheet, which needs no override. */
export const DEFAULT_ACCENT: AccentId = 'crimson'
