// M3: each prose paragraph and simple list item is a single source line (documentation-and-communication.md).
// A paragraph, list item or quote whose text continues on the next source line is wrapped, and so is a forced line
// break (two trailing spaces, a trailing backslash or <br>). Code, tables, HTML, front matter, headings, setext
// underlines and link definitions are not prose.
import { classify } from './markdown.mjs'

const SETEXT_UNDERLINE = /^\s{0,3}(=+|-+)\s*$/
const FORCED_BREAK = / {2,}$|\\$|<br\s*\/?>\s*$/i
const CALLOUT = /^\s*>\s*\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]\s*$/i
const QUOTED_STRUCTURE = /^\s*([-*+]|\d+[.)])\s|^\s*\||^\s*#/

function quoteIsProse(line) {
  const body = line.replace(/^\s*>\s?/, '')

  return !CALLOUT.test(line) && body.trim() !== '' && !QUOTED_STRUCTURE.test(body)
}

// The kind of run a line starts or continues, or null when it ends any run.
function runKind(entry, run) {
  if (entry.kind === 'prose') return run?.kind === 'list item' ? 'list item' : 'paragraph'
  if (entry.kind === 'list') return 'new list item'
  if (entry.kind === 'quote' && quoteIsProse(entry.line)) return 'quote'

  return null
}

/** The M3 findings of a Markdown text, on the blocks with a line `isChanged` accepts: [{ line, message }]. */
export function hardWrapFindings(text, isChanged) {
  const entries = classify(text)
  const findings = []
  let run = null

  const closeRun = () => {
    if (run && run.lines.length >= 2 && run.lines.some(isChanged)) {
      findings.push({ line: run.lines[0], message: `wrapped ${run.kind} over ${String(run.lines.length)} lines` })
    }

    run = null
  }

  for (let index = 0; index < entries.length; index += 1) {
    const entry = entries[index]
    const kind = runKind(entry, run)

    if (kind && FORCED_BREAK.test(entry.line) && isChanged(entry.number)) {
      findings.push({ line: entry.number, message: 'forced line break' })
    }

    if (entry.kind === 'prose' && SETEXT_UNDERLINE.test(entries[index + 1]?.line ?? 'x')) {
      closeRun()
      index += 1
    } else if (kind === 'new list item') {
      closeRun()
      run = { kind: 'list item', lines: [entry.number] }
    } else if (kind && run?.kind === kind) {
      run.lines.push(entry.number)
    } else {
      closeRun()
      if (kind) run = { kind, lines: [entry.number] }
    }
  }

  closeRun()

  return findings
}
