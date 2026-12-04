import assert from 'node:assert/strict'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { named, ruleNames } from '../lib/rule-names.mjs'
import { runCheck, unitFixture } from './fixtures.mjs'

const DIFF_CHECK = fileURLToPath(new URL('../checks/diff-check.mjs', import.meta.url))
// A diff check of the project, reduced to what it prints: a fixed result, where TREES becomes what it could read of the
// two trees it was given.
const check = (result) =>
  `const at = (flag) => process.argv[process.argv.indexOf(flag) + 1]
const kind = (tree) => require('node:child_process').execFileSync('git', ['cat-file', '-t', tree], { encoding: 'utf8' }).trim()
console.log('some progress')
console.log(JSON.stringify(${JSON.stringify(result)}).replace('TREES', kind(at('--base')) + ' ' + kind(at('--head'))))
`

describe('rule names', () => {
  test('a code takes its name among the failures and the review items, and a review entry only among the latter', () => {
    const names = ruleNames(['review:H8=moved-tests', 'H8=test-counts-kept', 'N1=kebab-case-file-names'])
    const finding = { rule: 'H8', file: 'a.test.ts', message: 'fewer tests' }

    assert.equal(named(finding, names.failures).rule, 'test-counts-kept')
    assert.equal(named(finding, names.review).rule, 'moved-tests')
    assert.equal(named({ ...finding, rule: 'N1' }, names.review).rule, 'kebab-case-file-names')
  })

  test('a code names its variants, and a rule that has a name already keeps it', () => {
    const names = ruleNames(['B7=backend-roles']).failures

    assert.deepEqual(named({ rule: 'B7-free-function', file: 'a.py', message: 'a function' }, names), {
      rule: 'backend-roles',
      file: 'a.py',
      message: '[B7-free-function] a function',
    })
    assert.equal(named({ rule: 'no-export-star', file: 'a.ts', message: 'x' }, names).rule, 'no-export-star')
  })
})

describe('diff-check', () => {
  test('gives the check the trees of the unit and names its findings from the repository root', () => {
    const result = {
      failures: [{ rule: 'N1', file: 'src/Bad.ts', line: 3, message: 'read TREES' }],
      review: [{ rule: 'H9', file: 'a.snap', message: 'snapshot updated' }],
    }
    const fixture = unitFixture({ 'client/check.cjs': check(result) }, { 'client/src/Bad.ts': 'export const a = 1\n' })

    try {
      const run = runCheck(
        fixture,
        DIFF_CHECK,
        ['N1=kebab-case-file-names', 'H9=snapshot-updated', '--', 'node', 'check.cjs'],
        join(fixture.top, 'client'),
      )

      assert.equal(run.code, 0)
      assert.deepEqual(run.findings, [
        { rule: 'kebab-case-file-names', file: 'client/src/Bad.ts', line: 3, message: 'read tree tree' },
        { rule: 'snapshot-updated', file: 'client/a.snap', message: 'snapshot updated' },
      ])
    } finally {
      fixture.remove()
    }
  })

  test('fails without a verdict when the check printed no result', () => {
    const fixture = unitFixture({ 'check.cjs': 'console.log("crashed")\nprocess.exit(1)\n' }, { 'a.ts': '1\n' })

    try {
      const run = runCheck(fixture, DIFF_CHECK, ['--', 'node', 'check.cjs'])

      assert.equal(run.code, 1)
      assert.equal(run.findings, null)
      assert.match(run.stdout, /did not print its result as JSON/)
    } finally {
      fixture.remove()
    }
  })
})
