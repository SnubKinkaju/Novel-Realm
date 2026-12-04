#!/usr/bin/env node
/**
 * Comment gate, on the comments a change adds to the Kotlin and Java sources, tests and build scripts of the project:
 *
 * - C1 — every new comment is listed for review: it stays only if it explains a real difficulty.
 * - C4 — a decorative comment or section separator fails.
 *
 * Tool directives (`noinspection`, `ktlint-disable`, `@formatter:off`) are not comments: change-scan lists them.
 *
 * Usage, from the project: node ../../tools/ci/linters/jvm/check-comments.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, parseArgs, readAt, report, scan } from './change-set.mjs'

const CODE = /\.(kt|kts|java)$/
const DIRECTIVE = /^\s*(\/\/|\/\*+)\s*(noinspection\b|ktlint-(disable|enable)|@formatter:(off|on)|language=|suppress\b|detekt:)/i

const DECORATIVE = [
  ['a separator run', /(----|====|\*\*\*\*\*|####|~~~~|____|\+\+\+\+|\/\/\/\/\/|\\\\\\\\|\|\|\|\||\.\.\.\.\.|<<<<|>>>>)/],
  ['box drawing', /[─-▟]/u],
  ['a region marker', /^\s*(\/\/|\/\*)\s*(<editor-fold\b|<\/editor-fold>|#?region\b|#?endregion\b|MARK:|SECTION:)/i],
  [
    'a section title',
    /^\s*(\/\/|\/\*+)\s*(helpers?|types?|constants?|utils?|utilities|exports?|imports?|components?|composables?|screens?|state|effects?|handlers?|callbacks?|render(ing)?|styles?|main|setup|private|public|internals?|api|queries|mutations|actions?|config(uration)?|variables?|functions?|interfaces?|properties|fields|constructors?|methods|overrides?|companion|previews?|getters?|setters?|dependencies)\s*:?\s*(\*\/)?\s*$/i,
  ],
]

function addedComments(file, head) {
  const source = readAt(file.path, head)

  if (source === null) return []

  return scan(source, file.path)
    .comments.filter(({ start, end }) => Array.from({ length: end - start + 1 }, (_, offset) => start + offset).some((line) => file.added.has(line)))
    .filter(({ text }) => !DIRECTIVE.test(text))
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['.'] }).filter((file) => file.status !== 'D' && CODE.test(file.path))
const failures = []
const review = []

for (const file of files) {
  for (const { text, start } of addedComments(file, args.head)) {
    const firstLine = text.split('\n')[0].slice(0, 160)
    const kinds = DECORATIVE.filter(([, pattern]) => pattern.test(text)).map(([kind]) => kind)

    if (kinds.length > 0) failures.push({ rule: 'C4', file: file.path, line: start, message: `${kinds.join(', ')}: ${firstLine}` })
    else review.push({ rule: 'C1', file: file.path, line: start, message: text })
  }
}

report({ failures, review }, args)
