#!/usr/bin/env node
/**
 * changed-lines-covered: the lines and the branches a unit of work changed in the web client are covered at 80 % at
 * least.
 *
 * It measures nothing itself: it reads the coverage report web-tests.mjs left in the folder of the unit, and so runs
 * after it. A report that is not there fails: reading it as empty would pass every change without measuring any.
 *
 * Usage, from apps/web:
 *
 *   node ../../tools/weaver/checks/web-coverage.mjs
 */
import { existsSync, readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { join, relative } from 'node:path'
import { changedCoverage, describeCoverage, sourceBranchStarts } from '../lib/changed-coverage.mjs'
import { webScope } from '../lib/web-tests.mjs'
import { unitOfWork } from '../lib/unit.mjs'

const unit = unitOfWork()
const report = join(unit.dir, 'coverage', 'coverage-final.json')

function verdict() {
  if (webScope(unit.files, relative(unit.top, process.cwd())).sourceFiles.length === 0) {
    return { pass: true, output: 'pass: the unit changed no source file of the web client' }
  }

  if (!existsSync(report)) return { pass: false, output: `no coverage report at ${report}: the coverage was not measured` }

  const ts = createRequire(join(process.cwd(), 'package.json'))('typescript')
  const result = changedCoverage(unit.files, JSON.parse(readFileSync(report, 'utf8')), unit.top, (path) =>
    sourceBranchStarts(ts, path, readFileSync(path, 'utf8')),
  )

  return { pass: result.pass, output: describeCoverage(result) }
}

const { pass, output } = verdict()

console.log(output)
process.exitCode = pass ? 0 : 1
