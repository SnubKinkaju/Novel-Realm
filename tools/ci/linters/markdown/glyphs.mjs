// M2: no emoji, Unicode icon or text-art diagram in Markdown (documentation-and-communication.md).
import { classify, withoutInlineCode } from './markdown.mjs'

// Forbidden anywhere, code blocks included: a glyph used as a picture.
const GLYPHS = [
  ['emoji', /[\p{Extended_Pictographic}\u{1F1E6}-\u{1F1FF}\u{1F3FB}-\u{1F3FF}⃣️‍]/u],
  ['box drawing', /[─-╿]/u],
  ['block element', /[▀-▟]/u],
  ['braille graph', /[⠀-⣿]/u],
  ['geometric shape', /[■-◿]/u],
  ['symbol or dingbat', /[☀-➿⬀-⯿⌀-⏿]/u],
  ['enclosed alphanumeric', /[①-⓿❶-➓]/u],
]

// Typography that stays allowed although \p{Extended_Pictographic} contains it: (c), (r), TM and the plain arrows.
const TYPOGRAPHY = /[©®™↔-↙]/gu

// ASCII art inside a plain fenced block: +----+ boxes, |---> arrows, a lone | or v connector.
const ASCII_ART = /(^|\s)\+[-=_]{2,}|[-=]{2,}\+(\s|$)|[-=]{2,}>|<[-=]{2,}|^\s*[|v^]\s*$|^\s*\|[^|]*\|\s*$/
const PLAIN_FENCES = new Set(['', 'text', 'txt', 'plain', 'plaintext', 'ascii', 'art'])

const codePoint = (character) => `U+${character.codePointAt(0).toString(16).toUpperCase()}`

function glyphIn(entry) {
  const visible = (entry.kind === 'code' ? entry.line : withoutInlineCode(entry.line)).replace(TYPOGRAPHY, ' ')

  for (const [name, pattern] of GLYPHS) {
    const hit = pattern.exec(visible)

    if (hit) return `${name} ${hit[0]} ${codePoint(hit[0])}`
  }

  return null
}

/** The M2 findings of a Markdown text, on the lines `isChanged` accepts: [{ line, message }]. */
export function glyphFindings(text, isChanged) {
  const findings = []
  let block = []

  const closeBlock = () => {
    const art = block.filter(({ line }) => ASCII_ART.test(line))

    if (art.length >= 2 && art.some(({ number }) => isChanged(number))) {
      findings.push({ line: art[0].number, message: `ASCII art: ${art[0].line.trim()}` })
    }

    block = []
  }

  for (const entry of classify(text)) {
    if (entry.kind === 'code' && PLAIN_FENCES.has(entry.lang)) block.push(entry)
    if (entry.kind === 'fence-close') closeBlock()
    if (!isChanged(entry.number)) continue

    const glyph = glyphIn(entry)

    if (glyph) findings.push({ line: entry.number, message: glyph })
  }

  closeBlock()

  return findings
}
