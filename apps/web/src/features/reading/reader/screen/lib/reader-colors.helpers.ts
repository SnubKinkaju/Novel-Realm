import type { CSSProperties } from 'react'

// The reader's page has colours of its own, set by its theme on --reader-fg and --reader-bg: its header, rails and
// buttons are mixed from them so that they suit any theme, light or dark.

/** The text colour of the page, faded into transparency. */
export function fadedForeground(percent: number): string {
  return `color-mix(in srgb, var(--reader-fg) ${String(percent)}%, transparent)`
}

/** The background of the page, faded into transparency. */
export function fadedBackground(percent: number): string {
  return `color-mix(in srgb, var(--reader-bg) ${String(percent)}%, transparent)`
}

/** The text colour of the page, laid over its background. */
export function foregroundOverBackground(percent: number): string {
  return `color-mix(in srgb, var(--reader-fg) ${String(percent)}%, var(--reader-bg))`
}

type ReaderPageStyle = CSSProperties & Record<'--reader-fg' | '--reader-bg', string>

/** The style of the reader's page, which sets the two colours everything on it is mixed from. */
export function readerPageStyle(foreground: string, background: string): ReaderPageStyle {
  return { '--reader-fg': foreground, '--reader-bg': background, background: 'var(--reader-bg)' }
}
