#!/usr/bin/env node
/**
 * Test erosion gate:
 *
 * - H8 — in a modified test file, the number of test cases and of `expect`
 *   calls does not decrease. When the change's test files together keep their
 *   total, the tests moved between files, and the decrease is listed for
 *   review; so it is when the same change deletes or shrinks source files.
 * - H9 — a deleted test file or an updated snapshot is listed for review.
 *
 * Cases are it/test call sites, including the rows of an `.each([...])`
 * table; expects are expect, expect.soft, expect.poll, expectTypeOf and
 * assertType calls. Counted with the TypeScript parser the web client has.
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-test-counts.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, parseArgs, readAt, report, typescript } from './change-set.mjs'

const ts = typescript()

const TEST_FILE = /^__tests__\/.+\.(test|spec)\.tsx?$/
const SNAPSHOT = /\.snap$|\/__snapshots__\//
const SOURCE = /^src\/.+\.tsx?$/

function calleeRoot(node) {
  let current = node

  while (current) {
    if (ts.isIdentifier(current)) return current.text
    if (!ts.isPropertyAccessExpression(current) && !ts.isCallExpression(current)) return null
    current = current.expression
  }

  return null
}

function tableRows(callee) {
  if (!ts.isCallExpression(callee)) return 1

  const [table] = callee.arguments

  return table && ts.isArrayLiteralExpression(table) ? Math.max(table.elements.length, 1) : 1
}

function isExpectCall(node, root) {
  if (['expect', 'expectTypeOf', 'assertType'].includes(root) && ts.isIdentifier(node.expression)) return true

  return root === 'expect' && ts.isPropertyAccessExpression(node.expression) && ['soft', 'poll'].includes(node.expression.name.text)
}

function countTests(path, source) {
  const kind = path.endsWith('x') ? ts.ScriptKind.TSX : ts.ScriptKind.TS
  const file = ts.createSourceFile(path, source, ts.ScriptTarget.Latest, true, kind)
  const counts = { cases: 0, expects: 0 }

  const visit = (node) => {
    if (ts.isCallExpression(node)) {
      const root = calleeRoot(node.expression)
      const outermost = !ts.isCallExpression(node.parent) || node.parent.expression !== node

      if ((root === 'it' || root === 'test') && outermost && node.arguments.length > 0) counts.cases += tableRows(node.expression)
      if (isExpectCall(node, root)) counts.expects += 1
    }

    ts.forEachChild(node, visit)
  }

  visit(file)

  return counts
}

function sourceShrank(files, args) {
  return files.some((file) => {
    if (!SOURCE.test(file.from)) return false
    if (file.status === 'D') return true

    const before = readAt(file.from, args.base)
    const after = readAt(file.path, args.head)

    return before !== null && after !== null && after.split('\n').length < before.split('\n').length
  })
}

// The cases and expects of every test file the change touches, before and after it.
function totals(files, args) {
  const sum = { before: { cases: 0, expects: 0 }, after: { cases: 0, expects: 0 } }
  const add = (target, counts) => {
    target.cases += counts.cases
    target.expects += counts.expects
  }

  for (const file of files.filter((entry) => TEST_FILE.test(entry.path) || TEST_FILE.test(entry.from))) {
    const before = file.status === 'A' ? null : readAt(file.from, args.base)
    const after = file.status === 'D' ? null : readAt(file.path, args.head)

    if (before !== null) add(sum.before, countTests(file.from, before))
    if (after !== null) add(sum.after, countTests(file.path, after))
  }

  return sum
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['src', '__tests__'] })
const shrank = sourceShrank(files, args)
const total = totals(files, args)
const moved = total.after.cases >= total.before.cases && total.after.expects >= total.before.expects
const failures = []
const review = []

for (const file of files) {
  if (SNAPSHOT.test(file.path) && file.status !== 'A') review.push({ rule: 'H9', file: file.path, message: 'snapshot updated' })
  if (!TEST_FILE.test(file.from)) continue
  if (file.status === 'D') {
    review.push({ rule: 'H9', file: file.from, message: 'test file deleted' })
    continue
  }

  const before = readAt(file.from, args.base)

  if (before === null || file.status === 'A') continue

  const old = countTests(file.from, before)
  const now = countTests(file.path, readAt(file.path, args.head) ?? '')

  if (now.cases >= old.cases && now.expects >= old.expects) continue

  const message = `cases ${String(old.cases)} -> ${String(now.cases)}, expects ${String(old.expects)} -> ${String(now.expects)}`

  if (moved)
    review.push({ rule: 'H8', file: file.path, message: `${message}; the change's test files keep their total, so the tests moved` })
  else if (shrank) review.push({ rule: 'H8', file: file.path, message: `${message}, with sources deleted or shrunk` })
  else failures.push({ rule: 'H8', file: file.path, message })
}

report({ failures, review }, args)
