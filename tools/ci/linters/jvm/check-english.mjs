#!/usr/bin/env node
/**
 * Language gate, on the lines a change adds to the Kotlin and Java sources, tests and build scripts of the project:
 *
 * - L1 — the text developers read is in English: a comment (line, block, KDoc or Javadoc) that a change adds or
 *   touches, the message of a log call (`log`, `logger`, `LOG` or `LOGGER` with `.trace`, `.debug`, `.info`, `.warn`
 *   or `.error`, the lambda of a Kotlin logger included, and Android's `Log` or `Timber` with `.v/d/i/w/e`), and the
 *   name of a test (a backticked Kotlin function name, the text of `@DisplayName`).
 *
 * A text is French when it holds a French accented letter (é è ê ë à â ç ù û ô î ï œ), or at least two distinct French
 * function words (le, la, les, des, une, pour, avec, sans, est, sont, dans, pas, qui, que, nous, vous, cette, ces, aux,
 * du) as whole words; what a comment quotes (code between backticks, product copy between double quotes or « ») and
 * its URLs are left out first. Any other string literal is product copy, which a user reads and which keeps its
 * language: it is never judged.
 *
 * Usage, from the project or the repository: node tools/ci/linters/jvm/check-english.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, parseArgs, readAt, report, scan } from './change-set.mjs'

const CODE = /\.(kt|kts|java)$/
const ACCENTS = /[éèêëàâçùûôîïœ]/iu
const FUNCTION_WORDS = new Set(['le', 'la', 'les', 'des', 'une', 'pour', 'avec', 'sans', 'est', 'sont', 'dans', 'pas', 'qui', 'que', 'nous', 'vous', 'cette', 'ces', 'aux', 'du'])
const LOG_CALL = /(?<!\w)(?:log|logger|LOG|LOGGER)\s*\.\s*(?:trace|debug|info|warn|error)\s*[({]|(?<!\w)(?:Log|Timber)\s*\.\s*[vdiwe]\s*\(/g
const DISPLAY_NAME = /@DisplayName\s*\(/g
const BACKTICKED_FUN = /\bfun\s+`([^`\n]+)`/g
const STRING_LITERAL = /"""[\s\S]*?"""|"(?:[^"\\\n]|\\.)*"/g
const QUOTED = /`[^`\n]*`|"[^"\n]*"|«[^»\n]*»|\bhttps?:\/\/\S+/g

/** Why a text reads as French, or null when it does not. */
function frenchSigns(text) {
  const accent = ACCENTS.exec(text)?.[0]
  const words = [...new Set(text.toLowerCase().split(/[^\p{L}]+/u))].filter((word) => FUNCTION_WORDS.has(word))

  if (accent !== undefined) return `the letter ${accent}`

  return words.length >= 2 ? `the words ${words.slice(0, 3).join(', ')}` : null
}

function lineAt(source, offset) {
  let line = 1

  for (let index = 0; index < offset; index += 1) if (source[index] === '\n') line += 1

  return line
}

/** The offset past the bracket that closes the one opened at `open`, counted on code whose literals are blanked. */
function closing(code, open) {
  const pairs = { '(': ')', '{': '}' }
  const opener = code[open]
  let depth = 0

  for (let index = open; index < code.length; index += 1) {
    if (code[index] === opener) depth += 1
    if (code[index] === pairs[opener]) depth -= 1
    if (depth === 0) return index + 1
  }

  return code.length
}

const touches = (file, start, end) => Array.from({ length: end - start + 1 }, (_, offset) => start + offset).some((line) => file.added.has(line))
const clip = (text) => text.replace(/\s+/g, ' ').trim().slice(0, 120)

/** The string literals of the calls a pattern finds in `code`, each with the line the call starts on. */
function callTexts(pattern, source, code) {
  return [...code.matchAll(pattern)].map((match) => {
    const open = match.index + match[0].length - 1
    const end = closing(code, open)
    const text = [...source.slice(open, end).matchAll(STRING_LITERAL)].map(([literal]) => literal).join(' ')

    return { text, start: lineAt(source, match.index), end: lineAt(source, end - 1) }
  })
}

function problems(file, head) {
  const source = readAt(file.path, head)

  if (source === null) return []

  const { comments, code } = scan(source, file.path)
  const texts = [
    ...comments.map(({ text, start, end }) => ({ kind: 'comment', text: text.replace(QUOTED, ' '), shown: text, start, end })),
    ...callTexts(LOG_CALL, source, code).map((call) => ({ kind: 'log message', ...call })),
    ...callTexts(DISPLAY_NAME, source, code).map((call) => ({ kind: 'test name', ...call })),
    ...[...code.matchAll(BACKTICKED_FUN)].map((match) => {
      const line = lineAt(source, match.index)

      return { kind: 'test name', text: match[1], start: line, end: line }
    }),
  ]

  return texts.flatMap(({ kind, text, shown = text, start, end }) => {
    const signs = touches(file, start, end) ? frenchSigns(text) : null

    return signs === null ? [] : [{ rule: 'L1', file: file.path, line: start, message: `French in a ${kind} (${signs}): ${clip(shown)}` }]
  })
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['.'] }).filter((file) => file.status !== 'D' && CODE.test(file.path))

report({ failures: files.flatMap((file) => problems(file, args.head)) }, args)
