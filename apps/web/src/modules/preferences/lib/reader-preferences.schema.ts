import { z } from 'zod'
import { DEFAULT_READER_PREFERENCES, READER_FONT_IDS, READER_THEME_IDS, READER_WIDTH_IDS } from '../constants/reader.constants'
import type { ReaderPreferences } from '../types/preferences.types'

const DEFAULTS = DEFAULT_READER_PREFERENCES

// Each setting falls back to its default on its own: a device keeps settings written by older versions of the site, or
// by another device through the account, and one stale field must not cost the others.
const readerPreferencesSchema = z
  .object({
    themeId: z.enum(READER_THEME_IDS).catch(DEFAULTS.themeId),
    fg: z.string().nullable().catch(DEFAULTS.fg),
    bg: z.string().nullable().catch(DEFAULTS.bg),
    fontId: z.enum(READER_FONT_IDS).catch(DEFAULTS.fontId),
    fontSize: z.number().catch(DEFAULTS.fontSize),
    lineHeight: z.number().catch(DEFAULTS.lineHeight),
    paragraphGap: z.number().catch(DEFAULTS.paragraphGap),
    fontWeight: z.number().catch(DEFAULTS.fontWeight),
    justify: z.boolean().catch(DEFAULTS.justify),
    widthId: z.enum(READER_WIDTH_IDS).catch(DEFAULTS.widthId),
    focusMode: z.boolean().catch(DEFAULTS.focusMode),
  })
  .catch({ ...DEFAULTS })

/** The reader's settings read from stored JSON: the defaults where it holds nothing usable. */
export function parseReaderPreferences(stored: unknown): ReaderPreferences {
  return readerPreferencesSchema.parse(stored ?? {})
}
