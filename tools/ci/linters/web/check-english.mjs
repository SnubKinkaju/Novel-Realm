#!/usr/bin/env node
/**
 * Language gate, on the lines a change adds to the TypeScript sources and tests of the web client:
 *
 * - L1 — the text developers read is in English: a comment that a change adds or touches, and the name of a test (the
 *   title of a `describe`, `it` or `test` call, `.each`, `.skip` and the like included).
 *
 * A text is French when it holds a French accented letter (é è ê ë à â ç ù û ô î ï œ), or at least two distinct French
 * function words (le, la, les, des, une, pour, avec, sans, est, sont, dans, pas, qui, que, nous, vous, cette, ces, aux,
 * du) as whole words; what a comment quotes (code between backticks, product copy between quotes or « ») and its URLs
 * are left out first. JSX text and every other string literal are product copy, which a user reads and which keeps its
 * language: they are never judged. The rule is the one of tools/ci/linters/jvm/check-english.mjs for Kotlin and Java.
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-english.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, matchSource, parseArgs, readAt, report } from './change-set.mjs'

const CODE = /\.(ts|tsx)$/
const ACCENTS = /[éèêëàâçùûôîïœ]/iu
const FUNCTION_WORDS = new Set(['le', 'la', 'les', 'des', 'une', 'pour', 'avec', 'sans', 'est', 'sont', 'dans', 'pas', 'qui', 'que', 'nous', 'vous', 'cette', 'ces', 'aux', 'du'])
const QUOTED = /`[^`\n]*`|"[^"\n]*"|'[^'\n]*'|«[^»\n]*»|\bhttps?:\/\/\S+/g
// The directives of tools, which are not prose: their reason after `--` still is.
const DIRECTIVE = /^\s*(\/\/|\/\*+|\{\/\*)\s*(eslint-disable\S*|eslint-enable|@ts-expect-error|ast-grep-ignore|\/\s*<reference[^>]*>)/

const COMMENT_RULE = 'id: comment\nlanguage: tsx\nrule: { kind: comment }'
const TITLE_RULE = [
  'id: title',
  'language: tsx',
  'rule:',
  '  any: [{ kind: string }, { kind: template_string }]',
  '  nthChild: 1',
  '  inside:',
  '    kind: arguments',
  '    inside:',
  '      kind: call_expression',
  "      has: { field: function, regex: '^(describe|it|test)\\b' }",
].join('\n')

/** Why a text reads as French, or null when it does not. */
function frenchSigns(text) {
  const accent = ACCENTS.exec(text)?.[0]
  const words = [...new Set(text.toLowerCase().split(/[^\p{L}]+/u))].filter((word) => FUNCTION_WORDS.has(word))

  if (accent !== undefined) return `the letter ${accent}`

  return words.length >= 2 ? `the words ${words.slice(0, 3).join(', ')}` : null
}

const touches = (file, start, end) => Array.from({ length: end - start + 1 }, (_, offset) => start + offset).some((line) => file.added.has(line))
const clip = (text) => text.replace(/\s+/g, ' ').trim().slice(0, 120)
const lines = (match) => ({ start: match.range.start.line + 1, end: match.range.end.line + 1 })

function problems(file, head) {
  const source = readAt(file.path, head)

  if (source === null) return []

  const texts = [
    ...matchSource(source, COMMENT_RULE).map((match) => {
      const prose = match.text.replace(DIRECTIVE, ' ')

      return { kind: 'comment', text: prose.replace(QUOTED, ' '), shown: match.text, ...lines(match) }
    }),
    ...matchSource(source, TITLE_RULE).map((match) => ({ kind: 'test name', text: match.text, shown: match.text, ...lines(match) })),
  ]

  return texts.flatMap(({ kind, text, shown, start, end }) => {
    const signs = touches(file, start, end) ? frenchSigns(text) : null

    return signs === null ? [] : [{ rule: 'L1', file: file.path, line: start, message: `French in a ${kind} (${signs}): ${clip(shown)}` }]
  })
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['src', '__tests__'] }).filter(
  (file) => file.status !== 'D' && CODE.test(file.path) && !file.path.endsWith('.d.ts'),
)

report({ failures: files.flatMap((file) => problems(file, args.head)) }, args)
