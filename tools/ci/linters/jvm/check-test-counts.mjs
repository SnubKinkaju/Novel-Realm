#!/usr/bin/env node
/**
 * Test erosion gate, on the Kotlin and Java tests of the project:
 *
 * - H8 — in a modified test file, the number of test cases and of assertions does not decrease. When the change's test
 *   files together keep their total, the tests moved between files, and the decrease is listed for review; so it is
 *   when the same change deletes or shrinks the source the test covers: the main source of the same module and package
 *   whose name the test's name starts with, shrunk by lines that are not blank.
 * - H9 — a deleted test file or an updated snapshot is listed for review.
 *
 * Cases are the `@Test` and `@ParameterizedTest` annotations; assertions are the calls whose name starts with `assert`
 * (JUnit, Truth, AssertJ, Compose test rules), `verify` and `fail`. Comments and literals are left out of the count.
 *
 * Usage, from the project: node ../../tools/ci/linters/jvm/check-test-counts.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, parseArgs, readAt, report, scan, SOURCE_FILE, sourceLocation } from './change-set.mjs'

const TEST_SETS = new Set(['test', 'androidTest'])
const SNAPSHOT = /\/snapshots?\/|\.snap$/
const CASE = /@(?:Test|ParameterizedTest|RepeatedTest|TestFactory)\b(?!\w)/g
const ASSERTION = /(?<![\w.])(?:assert\w*|verify\w*|fail)\s*(?:<[^>()]*>)?\s*[({]|\.(?:assert\w+|isEqualTo|isTrue|isFalse|isNull|isNotNull)\s*\(/g

const isTest = (path) => SOURCE_FILE.test(path) && TEST_SETS.has(sourceLocation(path)?.set ?? '')
const isSource = (path) => SOURCE_FILE.test(path) && sourceLocation(path)?.set === 'main'

function countTests(source, path) {
  const { code } = scan(source, path)

  return { cases: [...code.matchAll(CASE)].length, expects: [...code.matchAll(ASSERTION)].length }
}

const lineCount = (text) => text.split('\n').filter((line) => line.trim() !== '').length
const stemOf = (name) => name.replace(SOURCE_FILE, '')

/** The main sources the change deleted, or shrank by lines that are not blank. */
function shrunkSources(files, args) {
  return files.filter((file) => {
    if (!isSource(file.from)) return false
    if (file.status === 'D') return true

    const before = readAt(file.from, args.base)
    const after = readAt(file.path, args.head)

    return before !== null && after !== null && lineCount(after) < lineCount(before)
  })
}

/** Whether a shrunk source is the one a test covers: same module and package, and the test named after it. */
function coversShrunk(testPath, shrunk) {
  const test = sourceLocation(testPath)

  return shrunk.some((file) => {
    const source = sourceLocation(file.from)

    return source.module === test.module && source.packagePath === test.packagePath && stemOf(test.name).startsWith(stemOf(source.name))
  })
}

// The cases and assertions of every test file the change touches, before and after it.
function totals(files, args) {
  const sum = { before: { cases: 0, expects: 0 }, after: { cases: 0, expects: 0 } }
  const add = (target, counts) => {
    target.cases += counts.cases
    target.expects += counts.expects
  }

  for (const file of files.filter((entry) => isTest(entry.path) || isTest(entry.from))) {
    const before = file.status === 'A' ? null : readAt(file.from, args.base)
    const after = file.status === 'D' ? null : readAt(file.path, args.head)

    if (before !== null) add(sum.before, countTests(before, file.from))
    if (after !== null) add(sum.after, countTests(after, file.path))
  }

  return sum
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['.'] })
const shrunk = shrunkSources(files, args)
const total = totals(files, args)
const moved = total.after.cases >= total.before.cases && total.after.expects >= total.before.expects
const failures = []
const review = []

for (const file of files) {
  if (SNAPSHOT.test(file.path) && file.status !== 'A') review.push({ rule: 'H9', file: file.path, message: 'snapshot updated' })
  if (!isTest(file.from)) continue
  if (file.status === 'D') {
    review.push({ rule: 'H9', file: file.from, message: 'test file deleted' })
    continue
  }

  const before = readAt(file.from, args.base)

  if (before === null || file.status === 'A') continue

  const old = countTests(before, file.from)
  const now = countTests(readAt(file.path, args.head) ?? '', file.path)

  if (now.cases >= old.cases && now.expects >= old.expects) continue

  const message = `cases ${String(old.cases)} -> ${String(now.cases)}, assertions ${String(old.expects)} -> ${String(now.expects)}`

  if (moved) review.push({ rule: 'H8', file: file.path, message: `${message}; the change's test files keep their total, so the tests moved` })
  else if (coversShrunk(file.path, shrunk)) review.push({ rule: 'H8', file: file.path, message: `${message}, with sources deleted or shrunk` })
  else failures.push({ rule: 'H8', file: file.path, message })
}

report({ failures, review }, args)
