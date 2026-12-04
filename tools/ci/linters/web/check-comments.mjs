#!/usr/bin/env node
/**
 * Comment gate, on the comments a change adds to sources and tests:
 *
 * - C1 — every new comment is listed for review: it stays only if it explains
 *   a real difficulty.
 * - C4 — a decorative comment or section separator fails.
 *
 * Tool directives (eslint-disable, @ts-expect-error, v8 ignore...) are not
 * comments; the lint rules and the commit checks cover them (H1 to H4).
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-comments.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, matchSource, parseArgs, readAt, report } from './change-set.mjs'

const DIRECTIVE =
  /^\s*(\/\/|\/\*+|\{\/\*)\s*(eslint-disable|eslint-enable|eslint\s|global\s|@ts-(expect-error|ignore|nocheck|check)|prettier-ignore|(v8|c8|istanbul)\s+ignore|ast-grep-ignore|jscpd:ignore|@vitest-environment|@jsxImportSource|[#@]__PURE__|@vite-ignore|\/\s*<reference)/

const DECORATIVE = [
  ['a separator run', /(----|====|\*\*\*\*\*|####|~~~~|____|\+\+\+\+|\/\/\/\/\/|\\\\\\\\|\|\|\|\||\.\.\.\.\.|<<<<|>>>>)/],
  ['box drawing', /[─-▟]/u],
  ['a region marker', /^\s*(\/\/|\/\*|\{\/\*)\s*(#?region\b|#?endregion\b|MARK:|SECTION:)/i],
  [
    'a section title',
    /^\s*(\/\/|\/\*+)\s*(helpers?|types?|constants?|utils?|utilities|exports?|imports?|components?|hooks?|state|effects?|handlers?|render(ing)?|styles?|main|setup|private|public|internals?|api|queries|mutations|selectors?|actions?|config(uration)?|variables?|functions?|interfaces?|props)\s*:?\s*(\*\/)?\s*$/i,
  ],
]

const COMMENT_RULE = 'id: comment\nlanguage: tsx\nrule: { kind: comment }'
const CODE = /\.(ts|tsx|js|mjs|jsx)$/

function commentsOf(file, head) {
  const source = readAt(file.path, head)

  if (source === null) return []

  return matchSource(source, COMMENT_RULE)
    .map((match) => ({ text: match.text, start: match.range.start.line + 1, end: match.range.end.line + 1 }))
    .filter(({ start, end }) => Array.from({ length: end - start + 1 }, (_, offset) => start + offset).some((line) => file.added.has(line)))
    .filter(({ text }) => !DIRECTIVE.test(text))
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['src', '__tests__'] }).filter(
  (file) => file.status !== 'D' && CODE.test(file.path) && !file.path.endsWith('.d.ts'),
)
const failures = []
const review = []

for (const file of files) {
  for (const { text, start } of commentsOf(file, args.head)) {
    const firstLine = text.split('\n')[0].slice(0, 160)
    const kinds = DECORATIVE.filter(([, pattern]) => pattern.test(text)).map(([kind]) => kind)

    if (kinds.length > 0) failures.push({ rule: 'C4', file: file.path, line: start, message: `${kinds.join(', ')}: ${firstLine}` })
    else review.push({ rule: 'C1', file: file.path, line: start, message: text })
  }
}

report({ failures, review }, args)
