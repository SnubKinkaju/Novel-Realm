// A line classifier for Markdown source, enough for M2, M3 and M4: front matter, fenced code with its info string,
// HTML blocks, and one kind per remaining line (blank, heading, table, quote, list, indented, rule, link definition,
// prose).
const FENCE = /^(\s{0,3})(`{3,}|~{3,})\s*([^`\s]*)?/
const HTML_BLOCK = /^\s*<(details|summary|div|table|p|img|picture|br|!--)/i
const HTML_BLOCK_END = /-->\s*$|<\/(details|div|table|p)>\s*$/i

const LINE_KINDS = [
  ['blank', (line) => line.trim() === ''],
  ['heading', (line) => /^\s{0,3}#{1,6}\s/.test(line)],
  ['table', (line) => /^\s*\|/.test(line) || /^\s*[-:| ]+\|[-:| ]*$/.test(line)],
  ['quote', (line) => /^\s*>/.test(line)],
  ['list', (line) => /^\s*([-*+]|\d+[.)])\s+/.test(line)],
  ['indented', (line) => /^ {4,}\S/.test(line) || /^\t/.test(line)],
  ['rule', (line) => /^\s*(\*\s*){3,}$|^\s*(-\s*){3,}$|^\s*(_\s*){3,}$/.test(line)],
  ['link-definition', (line) => /^\s*\[[^\]]+\]:\s/.test(line)],
]

const kindOf = (line) => LINE_KINDS.find(([, test]) => test(line))?.[0] ?? 'prose'

function closesFence(line, fence) {
  const marker = FENCE.exec(line)?.[2]

  return marker !== undefined && marker[0] === fence.marker[0] && marker.length >= fence.marker.length && line.trim() === marker
}

/** One entry per source line: { number, line, kind, lang? }. */
export function classify(text) {
  const state = { frontMatter: text.startsWith('---\n'), fence: null, html: false }

  return text.split('\n').map((line, index) => {
    const number = index + 1

    if (state.frontMatter) {
      if (index > 0 && /^(---|\.\.\.)\s*$/.test(line)) state.frontMatter = false

      return { number, line, kind: 'front-matter' }
    }

    if (state.fence) {
      const { lang } = state.fence
      const closes = closesFence(line, state.fence)

      if (closes) state.fence = null

      return { number, line, kind: closes ? 'fence-close' : 'code', lang }
    }

    const opener = FENCE.exec(line)

    if (opener) {
      state.fence = { marker: opener[2], lang: (opener[3] ?? '').toLowerCase() }

      return { number, line, kind: 'fence-open', lang: state.fence.lang }
    }

    if (state.html) {
      state.html = line.trim() !== ''

      return { number, line, kind: 'html' }
    }

    if (HTML_BLOCK.test(line)) {
      state.html = !HTML_BLOCK_END.test(line)

      return { number, line, kind: 'html' }
    }

    return { number, line, kind: kindOf(line) }
  })
}

/** The line with its inline code spans blanked, so that quoted characters are not judged as prose. */
export function withoutInlineCode(line) {
  return line.replace(/(`+)[\s\S]*?\1/g, (span) => ' '.repeat(span.length))
}
