import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { readdirSync } from 'node:fs'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { callFixture, runCheck } from './fixtures.mjs'

const AS_UNIT = fileURLToPath(new URL('../warnings/as-unit.mjs', import.meta.url))
const DIFF_CHECK = fileURLToPath(new URL('../checks/diff-check.mjs', import.meta.url))
// What a check started by Weaver can read of its unit of work.
const READING = `const { execFileSync } = require('node:child_process')
const { readFileSync } = require('node:fs')
const top = execFileSync('git', ['rev-parse', '--show-toplevel'], { encoding: 'utf8' }).trim()
const env = { ...process.env, GIT_OBJECT_DIRECTORY: process.env.WEAVER_GIT_OBJECTS, GIT_ALTERNATE_OBJECT_DIRECTORIES: top + '/.git/objects' }
const git = (...args) => execFileSync('git', ['-C', top, ...args], { encoding: 'utf8', env }).trim()
const { WEAVER_BASE_TREE: base, WEAVER_HEAD_TREE: head } = process.env
`
// A check reduced to what it sees of the unit it is given.
const SEEING = `${READING}console.log(JSON.stringify({
  findings: [],
  changed: git('diff', '--name-status', base, head).split('\\n'),
  base: git('ls-tree', '-r', '--name-only', base).split('\\n'),
  head: git('ls-tree', '-r', '--name-only', head).split('\\n'),
  outside: [git('show', base + ':server/b.py'), git('show', head + ':server/b.py')],
  unit: JSON.parse(readFileSync(process.env.WEAVER_UNIT_DIFF, 'utf8')),
}))
`
// A diff check of the project that fails every file its change adds.
const NAMING = `${READING}const at = (flag) => process.argv[process.argv.indexOf(flag) + 1]
const here = execFileSync('git', ['diff', '--relative', '--name-status', at('--base'), at('--head')], { encoding: 'utf8', env })
const added = here.trim().split('\\n').filter((line) => line.startsWith('A'))
console.log(JSON.stringify({ failures: added.map((line) => ({ rule: 'N1', file: line.slice(2), message: 'added' })), review: [] }))
`
const PROJECT = {
  committed: {
    'client/src/a.ts': 'one\n',
    'client/src/old.ts': 'old\n',
    'client/seeing.cjs': SEEING,
    'client/naming.cjs': NAMING,
    'server/b.py': 'b\n',
  },
  earlier: { 'client/src/Earlier.ts': 'earlier\n', 'server/b.py': 'changed\n' },
}
const seenBy = (run) => JSON.parse(run.stdout.trim().split('\n').at(-1))

describe('a warning as a unit of work', () => {
  test('gives the check the project before the call and after it, with the earlier work of the task in both', () => {
    const fixture = callFixture({
      ...PROJECT,
      call: { 'client/src/a.ts': 'one\ntwo\n', 'client/src/New.ts': 'new\n', 'client/src/old.ts': null },
    })

    try {
      const run = runCheck(fixture, AS_UNIT, ['--', 'node', 'seeing.cjs'], join(fixture.top, 'client'))
      const seen = seenBy(run)

      assert.equal(run.code, 0, run.stdout)
      assert.deepEqual(seen.changed, ['A\tclient/src/New.ts', 'M\tclient/src/a.ts', 'D\tclient/src/old.ts'])
      assert.deepEqual(
        seen.base.filter((path) => path.startsWith('client/src/')),
        ['client/src/Earlier.ts', 'client/src/a.ts', 'client/src/old.ts'],
      )
      assert.deepEqual(
        seen.head.filter((path) => path.startsWith('client/src/')),
        ['client/src/Earlier.ts', 'client/src/New.ts', 'client/src/a.ts'],
      )
      assert.deepEqual(seen.outside, ['b', 'b'], 'outside the folder of the check, the project is as HEAD has it')
      assert.deepEqual(seen.unit, [
        { status: 'A', path: 'client/src/New.ts', oldPath: 'client/src/New.ts', added: [[1, 1]] },
        { status: 'M', path: 'client/src/a.ts', oldPath: 'client/src/a.ts', added: [[2, 2]] },
        { status: 'D', path: 'client/src/old.ts', oldPath: 'client/src/old.ts', added: [] },
      ])
      assert.equal(
        execFileSync('git', ['-C', fixture.top, 'diff', '--cached', '--name-only'], { encoding: 'utf8' }),
        '',
        'the index of the repository is left alone',
      )
      assert.deepEqual(readdirSync(join(fixture.top, '.git/weaver/sessions/s')), ['call-diff-1.json'], 'nothing is left of the run')
    } finally {
      fixture.remove()
    }
  })

  test('a diff check of the project then judges what the call added, and not what the task added before it', () => {
    const fixture = callFixture({ ...PROJECT, call: { 'client/src/Call.ts': 'call\n' } })
    const command = ['--', 'node', DIFF_CHECK, 'N1=kebab-case-file-names', '--', 'node', 'naming.cjs']

    try {
      const run = runCheck(fixture, AS_UNIT, command, join(fixture.top, 'client'))

      assert.equal(run.code, 0, run.stdout)
      assert.deepEqual(run.findings, [{ rule: 'kebab-case-file-names', file: 'client/src/Call.ts', message: 'added' }])
    } finally {
      fixture.remove()
    }
  })

  test('with --created, the check only runs for a call that created a file', () => {
    const failing = ['--created', '--', 'node', '-e', 'console.log("ran"); process.exit(3)']
    const edit = callFixture({ ...PROJECT, call: { 'client/src/a.ts': 'one\ntwo\n', 'client/src/old.ts': null } })
    const creation = callFixture({ ...PROJECT, call: { 'client/src/New.ts': 'new\n' } })

    try {
      const quiet = runCheck(edit, AS_UNIT, failing, join(edit.top, 'client'))
      const run = runCheck(creation, AS_UNIT, failing, join(creation.top, 'client'))

      assert.equal(quiet.code, 0)
      assert.deepEqual(quiet.findings, [], 'a check read by its findings is answered too')
      assert.equal(run.code, 3, 'how the check ends is passed on')
      assert.match(run.stdout, /^ran$/m)
    } finally {
      edit.remove()
      creation.remove()
    }
  })

  test('says how it is used, and that Weaver starts it', () => {
    const fixture = callFixture({ ...PROJECT, call: { 'client/src/a.ts': 'two\n' } })

    try {
      const bare = runCheck(fixture, AS_UNIT, ['node', 'seeing.cjs'])
      const unknown = runCheck(fixture, AS_UNIT, ['--sometimes', '--', 'node', 'seeing.cjs'])
      const alone = runCheck({ ...fixture, env: { ...process.env, WEAVER_CALL_DIFF: '', WEAVER_GIT_OBJECTS: '' } }, AS_UNIT, ['--', 'true'])

      assert.equal(bare.code, 2)
      assert.match(bare.stdout, /^usage: node tools\/weaver\/warnings\/as-unit\.mjs \[--created\] -- <command>/)
      assert.equal(unknown.code, 2)
      assert.equal(alone.code, 2)
      assert.match(alone.stdout, /run by Weaver right after a tool call\. Not set: WEAVER_CALL_DIFF, WEAVER_GIT_OBJECTS\./)
    } finally {
      fixture.remove()
    }
  })
})
