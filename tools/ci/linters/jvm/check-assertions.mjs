#!/usr/bin/env node
/**
 * Assertion candidates, on the lines a change adds to the main Kotlin sources of the project:
 *
 * - T6 — each new non-null assertion `!!` and each new unchecked cast `as Type` is listed for the reviewer, who
 *   reports the ones that hide a type error or force external data (API responses, storage, navigation arguments,
 *   intents) into a type instead of decoding it. A safe cast `as?` and an import alias are not listed.
 *
 * Usage, from the project: node ../../tools/ci/linters/jvm/check-assertions.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, parseArgs, readAt, report, scan, sourceLocation } from './change-set.mjs'

const KOTLIN = /\.kt$/
const ASSERTIONS = [
  ['non-null assertion', /!!/],
  ['unchecked cast', /(?<![\w.])as(?![\w?])\s+[A-Z(]/],
]

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['.'] }).filter((file) => file.status !== 'D' && KOTLIN.test(file.path) && sourceLocation(file.path)?.set === 'main')
const review = []

for (const file of files) {
  const source = readAt(file.path, args.head) ?? ''
  const original = source.split('\n')
  const code = scan(source, file.path).code.split('\n')

  code.forEach((line, index) => {
    if (!file.added.has(index + 1) || /^\s*import\b/.test(line)) return

    for (const [kind, pattern] of ASSERTIONS) {
      if (pattern.test(line)) review.push({ rule: 'T6', file: file.path, line: index + 1, message: `${kind}: ${original[index].trim().slice(0, 160)}` })
    }
  })
}

report({ failures: [], review }, args)
