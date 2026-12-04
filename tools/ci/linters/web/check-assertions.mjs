#!/usr/bin/env node
/**
 * T6: lists the type assertions (`value as T`) a change adds, `as const`
 * apart, for review. A double assertion (`as unknown as T`) is marked. ESLint
 * already refuses the angle-bracket form and assertions on object literals.
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-assertions.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, matchSource, parseArgs, readAt, report } from './change-set.mjs'

const ASSERTION_RULE = [
  'id: assertion',
  'language: tsx',
  'rule:',
  '  kind: as_expression',
  '  all:',
  "    - not: { regex: 'as\\s+const$' }",
  '    - not: { inside: { kind: as_expression } }',
].join('\n')

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['src', '__tests__'] }).filter(
  (file) => file.status !== 'D' && /\.tsx?$/.test(file.path) && !file.path.endsWith('.d.ts'),
)

const review = files.flatMap((file) => {
  const source = readAt(file.path, args.head)

  if (source === null) return []

  return matchSource(source, ASSERTION_RULE)
    .filter((match) => file.added.has(match.range.start.line + 1) || file.added.has(match.range.end.line + 1))
    .map((match) => {
      const text = match.text.replace(/\s+/g, ' ')
      const kind = /\bas unknown as\b/.test(text) ? 'double assertion' : 'assertion'

      return { rule: 'T6', file: file.path, line: match.range.end.line + 1, message: `${kind}: ${text.slice(-120)}` }
    })
})

report({ failures: [], review }, args)
