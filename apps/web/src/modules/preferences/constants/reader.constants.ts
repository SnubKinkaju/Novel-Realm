import type { ReaderFontId, ReaderPreferences, ReaderTheme, ReaderThemeId, ReaderWidthId, SliderRange } from '../types/preferences.types'

// The ids in the order the settings list them.
export const READER_THEME_IDS = ['clair', 'sepia', 'sombre', 'oled'] as const satisfies readonly ReaderThemeId[]

export const READER_FONT_IDS = ['sans', 'serif', 'dyslexic'] as const satisfies readonly ReaderFontId[]

export const READER_WIDTH_IDS = ['narrow', 'medium', 'wide', 'full'] as const satisfies readonly ReaderWidthId[]

// The page colours of each reading theme: values the reader's page applies, the way the accents are, not classes.
export const READER_THEMES: Readonly<Record<ReaderThemeId, ReaderTheme>> = {
  clair: { label: 'Clair', fg: '#1b1b1f', bg: '#fbfbf7' },
  sepia: { label: 'Sépia', fg: '#4a3c2c', bg: '#f3e9d6' },
  sombre: { label: 'Sombre', fg: '#d7d7dd', bg: '#17171b' },
  oled: { label: 'Noir', fg: '#c9c9d1', bg: '#000000' },
}

export const READER_FONTS: Readonly<Record<ReaderFontId, { label: string; stack: string }>> = {
  sans: { label: 'Sans', stack: "'Figtree Variable', system-ui, sans-serif" },
  serif: { label: 'Serif', stack: "'Iowan Old Style', Georgia, 'Times New Roman', serif" },
  // OpenDyslexic is not bundled: without it installed, the stack falls back to fonts known to read well.
  dyslexic: { label: 'Dyslexie', stack: "'OpenDyslexic', 'Atkinson Hyperlegible', 'Comic Sans MS', sans-serif" },
}

export const READER_WIDTHS: Readonly<Record<ReaderWidthId, { label: string; max: string }>> = {
  narrow: { label: 'Étroite', max: '36rem' },
  medium: { label: 'Moyenne', max: '44rem' },
  wide: { label: 'Large', max: '56rem' },
  full: { label: 'Pleine', max: '80rem' },
}

export const READER_WEIGHTS: readonly { label: string; value: number }[] = [
  { label: 'Léger', value: 300 },
  { label: 'Normal', value: 400 },
  { label: 'Gras', value: 600 },
]

export const FONT_SIZE_RANGE: SliderRange = { min: 14, max: 30, step: 1 }

export const LINE_HEIGHT_RANGE: SliderRange = { min: 1.3, max: 2.4, step: 0.1 }

export const PARAGRAPH_GAP_RANGE: SliderRange = { min: 0.4, max: 2.4, step: 0.1 }

export const DEFAULT_READER_PREFERENCES: Readonly<ReaderPreferences> = {
  themeId: 'sombre',
  fg: null,
  bg: null,
  fontId: 'serif',
  fontSize: 19,
  lineHeight: 1.7,
  paragraphGap: 1.1,
  fontWeight: 400,
  justify: false,
  widthId: 'medium',
  focusMode: false,
}
