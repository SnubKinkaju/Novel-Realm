import assert from 'node:assert/strict'
import { existsSync, mkdirSync, realpathSync, symlinkSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { changedCoverage, describeCoverage, sourceBranchStarts } from '../lib/changed-coverage.mjs'
import { WEB, runInWeb, unitDir } from './web.mjs'
import { unitFixture } from './fixtures.mjs'

const WEB_COVERAGE = fileURLToPath(new URL('../checks/web-coverage.mjs', import.meta.url))
// The branches are told apart with the TypeScript of the web client, which is only there once it is installed.
const WEB_MODULES = fileURLToPath(new URL(`../../../${WEB}/node_modules`, import.meta.url))
const WITHOUT_TYPESCRIPT = existsSync(join(WEB_MODULES, 'typescript')) ? false : 'the web client dependencies are not installed'

const changed = (path, ...added) => ({ status: 'M', path, oldPath: path, added })
const at = (line, column = 0) => ({ start: { line, column } })

// A report of one file, from the hits of the statements that start on each line.
function report(path, hits, branches = {}) {
  const lines = Object.keys(hits)
  const statementMap = Object.fromEntries(lines.map((line, index) => [String(index), at(Number(line))]))
  const s = Object.fromEntries(lines.map((line, index) => [String(index), hits[line]]))

  return { [path]: { statementMap, s, branchMap: {}, b: {}, ...branches } }
}

const noBranch = () => new Set()

describe('the coverage of the changed lines (Q2)', () => {
  test('counts the changed lines a statement starts on, and names the ones no test ran', () => {
    const files = [changed('src/feature.ts', [1, 2])]

    assert.equal(changedCoverage(files, report('/repo/src/feature.ts', { 1: 1, 2: 3 }), '/repo', noBranch).pass, true)

    const partly = changedCoverage(files, report('/repo/src/feature.ts', { 1: 1, 2: 0 }), '/repo', noBranch)

    assert.equal(partly.pass, false)
    assert.deepEqual(partly.lines, { total: 2, covered: 1 })
    assert.deepEqual(partly.files[0].uncoveredLines, [2])
  })

  test('leaves out the lines the unit did not change', () => {
    const result = changedCoverage(
      [changed('src/feature.ts', [2, 2])],
      report('/repo/src/feature.ts', { 1: 0, 2: 1, 3: 0 }),
      '/repo',
      noBranch,
    )

    assert.equal(result.pass, true)
    assert.deepEqual(result.lines, { total: 1, covered: 1 })
  })

  test('passes at 80 % of the changed lines, not below', () => {
    const files = [changed('src/feature.ts', [1, 5])]
    const covered = (hits) => changedCoverage(files, report('/repo/src/feature.ts', hits), '/repo', noBranch).pass

    assert.equal(covered({ 1: 1, 2: 1, 3: 1, 4: 1, 5: 0 }), true)
    assert.equal(covered({ 1: 1, 2: 1, 3: 1, 4: 0, 5: 0 }), false)
  })

  test('a file the report leaves out is outside the coverage scope, and so is a deleted one: they count for nothing', () => {
    const files = [changed('src/elsewhere.ts', [1, 1]), { ...changed('src/feature.ts', [1, 1]), status: 'D' }]
    const result = changedCoverage(files, report('/repo/src/feature.ts', { 1: 0 }), '/repo', noBranch)

    assert.equal(result.pass, true)
    assert.equal(result.lines.total, 0)
  })

  test('counts a branch arm that starts on a changed line where the source branches, and no other', () => {
    const branches = {
      branchMap: {
        // An if whose else arm has no place of its own: it takes the place of the if.
        0: { type: 'if', loc: at(2, 2), locations: [at(2, 14), { start: { line: 2, column: null } }] },
        // What the React Compiler added: it starts where the source does not branch.
        1: { type: 'if', loc: at(2, 0), locations: [at(2, 0), at(2, 0)] },
        2: { type: 'cond-expr', loc: at(9, 4), locations: [at(9, 4), at(9, 8)] },
      },
      b: { 0: [4, 0], 1: [0, 0], 2: [0, 0] },
    }
    const starts = () => new Set(['2:14', '2:2', '9:4', '9:8'])
    const result = changedCoverage([changed('src/feature.ts', [2, 2])], report('/repo/src/feature.ts', { 2: 4 }, branches), '/repo', starts)

    assert.deepEqual(result.branches, { total: 2, covered: 1 })
    assert.deepEqual(result.files[0].uncoveredBranches, ['if@2'])
    assert.equal(result.pass, false)
  })

  test('says what is covered, then the lines and the branches that are not, file by file', () => {
    const result = {
      lines: { total: 4, covered: 3 },
      branches: { total: 0, covered: 0 },
      files: [{ path: 'apps/web/src/feature.ts', lines: 4, uncoveredLines: [7], branches: 0, uncoveredBranches: ['if@7'] }],
      pass: false,
    }

    assert.equal(
      describeCoverage(result),
      [
        'changed lines 3/4 (75.0%), changed branches 0/0 (100.0%), minimum 80%',
        'apps/web/src/feature.ts: uncovered lines 7',
        'apps/web/src/feature.ts: uncovered branches if@7',
      ].join('\n'),
    )
  })
})

describe('where a source branches', { skip: WITHOUT_TYPESCRIPT }, () => {
  test('are the arms of its conditions, its logical operators and its default parameters', () => {
    const ts = createRequire(join(WEB_MODULES, '..', 'package.json'))('typescript')
    const source = ['export function pick(a: number, b = 2) {', '  if (a > b) return a', '  return a > 0 ? a : b || 1', '}', ''].join('\n')

    assert.deepEqual([...sourceBranchStarts(ts, 'pick.ts', source)].sort(), ['1:36', '2:13', '2:2', '3:17', '3:21', '3:26'])
  })
})

describe('web-coverage', () => {
  const source = 'export const a = 1\nexport const b = 2\n'

  function measured(hits) {
    const fixture = unitFixture({ [`${WEB}/src/feature.ts`]: '\n' }, { [`${WEB}/src/feature.ts`]: source })
    const coverage = join(unitDir(fixture), 'coverage')

    mkdirSync(coverage, { recursive: true })
    writeFileSync(
      join(coverage, 'coverage-final.json'),
      JSON.stringify(report(join(realpathSync(fixture.top), WEB, 'src/feature.ts'), hits)),
    )
    symlinkSync(WEB_MODULES, join(fixture.top, WEB, 'node_modules'))

    return fixture
  }

  test('fails when no report was left: nothing was measured, which is not the same as nothing to measure', () => {
    const fixture = unitFixture({ [`${WEB}/src/feature.ts`]: '\n' }, { [`${WEB}/src/feature.ts`]: source })

    try {
      const run = runInWeb(fixture, WEB_COVERAGE)

      assert.equal(run.code, 1, run.output)
      assert.match(run.output, /no coverage report at .*coverage-final\.json: the coverage was not measured/)
    } finally {
      fixture.remove()
    }
  })

  test('passes without a report for a unit that changed no source of the web client', () => {
    const fixture = unitFixture({ [`${WEB}/__tests__/a.test.ts`]: '1\n' }, { [`${WEB}/__tests__/a.test.ts`]: '2\n' })

    try {
      const run = runInWeb(fixture, WEB_COVERAGE)

      assert.equal(run.code, 0, run.output)
      assert.match(run.output, /changed no source file of the web client/)
    } finally {
      fixture.remove()
    }
  })

  test('passes when the tests ran the changed lines', { skip: WITHOUT_TYPESCRIPT }, () => {
    const fixture = measured({ 1: 1, 2: 1 })

    try {
      const run = runInWeb(fixture, WEB_COVERAGE)

      assert.equal(run.code, 0, run.output)
      assert.match(run.output, /changed lines 2\/2 \(100\.0%\)/)
    } finally {
      fixture.remove()
    }
  })

  test('fails with the changed lines no test ran', { skip: WITHOUT_TYPESCRIPT }, () => {
    const fixture = measured({ 1: 1, 2: 0 })

    try {
      const run = runInWeb(fixture, WEB_COVERAGE)

      assert.equal(run.code, 1, run.output)
      assert.match(run.output, /changed lines 1\/2 \(50\.0%\)/)
      assert.match(run.output, /apps\/web\/src\/feature\.ts: uncovered lines 2/)
    } finally {
      fixture.remove()
    }
  })
})
