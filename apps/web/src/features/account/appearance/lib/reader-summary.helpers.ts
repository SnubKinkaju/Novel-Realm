import { READER_FONTS, READER_THEMES, READER_WIDTHS, type ReaderPreferences } from '@/modules/preferences'

interface ReaderSetting {
  label: string
  value: string
}

/** The reader's settings as the Appearance tab lists them. */
export function readerSummaryOf(preferences: ReaderPreferences): ReaderSetting[] {
  return [
    { label: 'Thème', value: READER_THEMES[preferences.themeId].label },
    { label: 'Police', value: READER_FONTS[preferences.fontId].label },
    { label: 'Taille', value: `${String(preferences.fontSize)} px` },
    { label: 'Interligne', value: preferences.lineHeight.toFixed(1) },
    { label: 'Largeur', value: READER_WIDTHS[preferences.widthId].label },
    { label: 'Alignement', value: preferences.justify ? 'Justifié' : 'Gauche' },
  ]
}
