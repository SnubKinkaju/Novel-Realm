#!/usr/bin/env node
/**
 * Runs the tests of the web client that a unit of work calls for: the ones related to the code it changed, or all of
 * them when it deleted code. The coverage of the run is left in the folder of the unit, where web-coverage.mjs reads it.
 *
 * A run in which tests only timed out is not held against the unit at once: the files that failed run again alone, with
 * two workers, and the check passes with a note when they pass then.
 *
 * Usage, from apps/web:
 *
 *   node ../../tools/weaver/checks/web-tests.mjs
 */
import { join, relative } from 'node:path'
import { webScope, flakyFiles, vitestArgs } from '../lib/web-tests.mjs'
import { run } from '../lib/run.mjs'
import { unitOfWork } from '../lib/unit.mjs'

const unit = unitOfWork()
const scope = webScope(unit.files, relative(unit.top, process.cwd()))
const vitest = (args) => run(unit, process.cwd(), 'node_modules/.bin/vitest', args)

async function verdict() {
  if (scope.codeFiles.length === 0 && !scope.deletesCode) {
    return { pass: true, output: 'pass: the unit changed no code of the web client' }
  }

  const tests = await vitest(vitestArgs(scope, join(unit.dir, 'coverage')))

  if (tests.code === 0) return { pass: true, output: tests.output }

  const flaky = flakyFiles(tests.output)
  const alone = flaky.length === 0 ? null : await vitest(['run', '--maxWorkers=2', ...flaky])

  if (alone?.code !== 0) return { pass: false, output: tests.output }

  const notes = flaky.map((file) => `pass: ${file} timed out among the other checks and passed alone`)

  return { pass: true, output: [tests.output.trimEnd(), ...notes].join('\n') }
}

const { pass, output } = await verdict()

console.log(output.trimEnd())
process.exitCode = pass ? 0 : 1
