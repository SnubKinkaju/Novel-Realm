export interface Paragraph {
  /** The paragraph's position in the chapter: the text alone is no identity, as a chapter may repeat a line. */
  id: string
  text: string
}

function nonEmptyLines(content: string, separator: RegExp): string[] {
  return content
    .split(separator)
    .map((line) => line.trim())
    .filter((line) => line !== '')
}

/** A chapter's text cut into paragraphs: on blank lines, or on single line breaks when it has no blank line. */
export function splitParagraphs(content: string): Paragraph[] {
  const byBlankLine = nonEmptyLines(content, /\n{2,}/)
  const paragraphs = byBlankLine.length > 1 ? byBlankLine : nonEmptyLines(content, /\n/)

  return paragraphs.map((text, position) => ({ id: `paragraph-${String(position)}`, text }))
}
