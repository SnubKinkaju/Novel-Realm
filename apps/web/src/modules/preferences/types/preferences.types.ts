export type AccentId = 'crimson' | 'ember' | 'amber' | 'emerald' | 'azure' | 'violet'

export interface Accent {
  id: AccentId
  label: string
  primary: string
  active: string
  /** The colour of text laid on the accent, such as a button's: dark on the light accents. */
  foreground: string
}

/** The preferences the account stores for every device: an object the API keeps without reading it. */
export interface AppPreferences {
  accent: AccentId
  reader?: unknown
}

export type ReaderThemeId = 'clair' | 'sepia' | 'sombre' | 'oled'

export type ReaderFontId = 'sans' | 'serif' | 'dyslexic'

export type ReaderWidthId = 'narrow' | 'medium' | 'wide' | 'full'

/** How the reader lays a chapter out, stored on the device and copied to the account. */
export interface ReaderPreferences {
  themeId: ReaderThemeId
  /** A colour the reader picked over the theme's, or null for the theme's own. */
  fg: string | null
  bg: string | null
  fontId: ReaderFontId
  /** In pixels. */
  fontSize: number
  /** Unitless, as CSS line-height. */
  lineHeight: number
  /** In em. */
  paragraphGap: number
  fontWeight: number
  justify: boolean
  widthId: ReaderWidthId
  focusMode: boolean
}

export interface ReaderTheme {
  label: string
  fg: string
  bg: string
}

/** The bounds of a slider of the reader's settings. */
export interface SliderRange {
  min: number
  max: number
  step: number
}
