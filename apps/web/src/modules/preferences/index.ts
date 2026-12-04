export { ACCENTS } from './constants/accent.constants'
export {
  FONT_SIZE_RANGE,
  LINE_HEIGHT_RANGE,
  PARAGRAPH_GAP_RANGE,
  READER_FONT_IDS,
  READER_FONTS,
  READER_THEME_IDS,
  READER_THEMES,
  READER_WEIGHTS,
  READER_WIDTH_IDS,
  READER_WIDTHS,
} from './constants/reader.constants'
export { useAccent } from './hooks/use-accent'
export { useReaderPreferences } from './hooks/use-reader-preferences'
export { hydratePreferences, resetReaderPreferences, schedulePreferencesSync } from './lib/preferences-sync.service'
export { restoreDefaultReaderPreferences, selectReaderTheme, updateReaderPreference } from './lib/reader-preferences.service'
export { applyStoredAccent, setAccent } from './state/accent.storage'
export type { ReaderPreferences, SliderRange } from './types/preferences.types'
