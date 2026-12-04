import assert from 'node:assert/strict'
import { execFile } from 'node:child_process'
import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { promisify } from 'node:util'
import { addedFailureLines } from '../lib/failure-lines.mjs'
import { WEB, installTools, runInWeb, unitDir } from './web.mjs'
import { unitFixture } from './fixtures.mjs'

const execFileAsync = promisify(execFile)
const WHOLE_PROJECT = fileURLToPath(new URL('../checks/whole-project.mjs', import.meta.url))
const TYPE_ERROR = "error TS2322: Type 'string' is not assignable to type 'number'."
// A linter of the whole web client, reduced to what it prints: one diagnostic per line of `src` that says BAD, as tsc words
// them, then a timing. It leaves a line in `runs.log` each time it runs.
const LINT = `const { appendFileSync, readFileSync, readdirSync } = require('node:fs')
const { join } = require('node:path')
let failed = false
appendFileSync('runs.log', 'run\\n')
for (const name of readdirSync('src').sort()) {
  readFileSync(join('src', name), 'utf8').split('\\n').forEach((text, index) => {
    if (!text.includes('BAD')) return
    failed = true
    console.log(join(process.cwd(), 'src', name) + '(' + String(index + 1) + ',1): error TS1: ' + text.trim())
  })
}
console.log('Done in 0.3s')
process.exit(failed ? 1 : 0)
`
// One project of several, as tsc takes them: it fails when the source it is given says BAD, and leaves the file it is
// told to keep.
const PROJECT = `const { readFileSync, writeFileSync } = require('node:fs')
const [source, kept] = process.argv.slice(2)
writeFileSync(kept, 'built')
if (readFileSync(source, 'utf8').includes('BAD')) {
  console.log(source + ': error BAD')
  process.exit(1)
}
`

function linted(base, head) {
  const fixture = unitFixture(
    Object.fromEntries(Object.entries(base).map(([name, text]) => [`${WEB}/src/${name}`, text])),
    Object.fromEntries(Object.entries(head).map(([name, text]) => [`${WEB}/src/${name}`, text])),
  )

  installTools(fixture, { lint: LINT })

  return { fixture, lint: () => runInWeb(fixture, WHOLE_PROJECT, ['--', 'node_modules/.bin/lint']) }
}

const baseWeb = (fixture) => join(unitDir(fixture), 'trees', `${fixture.env.WEAVER_BASE_TREE}-apps_web`, WEB)

describe('the failures a unit added, among those of its base', () => {
  test('moving an existing diagnostic does not add a failure', () => {
    const before = `/base/src/example.ts(1,7): ${TYPE_ERROR}`
    const after = `/current/src/example.ts(20,9): ${TYPE_ERROR}`

    assert.deepEqual(addedFailureLines(after, before, '/current', '/base'), [])
  })

  test('a second identical diagnostic is a new failure', () => {
    const before = `src/example.ts(1,7): ${TYPE_ERROR}`
    const added = addedFailureLines(`${before}\nsrc/example.ts(2,7): ${TYPE_ERROR}`, before, '/current', '/base')

    assert.equal(added.length, 1)
    assert.match(added[0], /src\/example\.ts.*TS2322/)
  })

  test('removing one occurrence of a diagnostic adds nothing', () => {
    const after = `src/example.ts(1,7): ${TYPE_ERROR}`

    assert.deepEqual(addedFailureLines(after, `${after}\nsrc/example.ts(2,7): ${TYPE_ERROR}`, '/current', '/base'), [])
  })

  test('the numbers of a message stay part of what it says', () => {
    const before = 'src/example.ts(1,7): error TS2322: Value:1 is invalid.'
    const after = 'src/example.ts(1,7): error TS2322: Value:2 is invalid.'

    assert.match(addedFailureLines(after, before, '/current', '/base').join('\n'), /Value:2/)
  })

  test('an ESLint diagnostic stays with the file it stands under', () => {
    const before =
      '/base/src/first.ts\n  1:1  error  First problem  first-rule\n/base/src/second.ts\n  1:1  error  Second problem  second-rule'
    const after =
      '/current/src/first.ts\n  1:1  error  Second problem  second-rule\n/current/src/second.ts\n  1:1  error  First problem  first-rule'
    const added = addedFailureLines(after, before, '/current', '/base')

    assert.equal(added.length, 2)
    assert.match(added.join('\n'), /first\.ts.*Second problem/)
    assert.match(added.join('\n'), /second\.ts.*First problem/)
  })

  test('an ESLint diagnostic that moved adds nothing', () => {
    const before = '/base/src/example.ts\n  1:1  error  Problem  example-rule'
    const after = '/current/src/example.ts\n  12:8  error  Problem  example-rule'

    assert.deepEqual(addedFailureLines(after, before, '/current', '/base'), [])
  })

  test('timings and totals are not failures', () => {
    assert.deepEqual(
      addedFailureLines('> web@0.0.0 lint\n✖ 3 problems (3 errors)\nDone in 2.1s\nran 12 ms', '', '/current', '/base'),
      [],
    )
  })
})

describe('whole-project', () => {
  test('a command that passes is not run on the base', () => {
    const { fixture, lint } = linted({ 'a.ts': 'const a = 1\n' }, { 'a.ts': 'const a = 2\n' })

    try {
      const run = lint()

      assert.equal(run.code, 0, run.output)
      assert.match(run.output, /Done in/)
      assert.equal(existsSync(join(unitDir(fixture), 'trees')), false)
    } finally {
      fixture.remove()
    }
  })

  test('a failure the base does not have fails with what the command printed', () => {
    const { fixture, lint } = linted({ 'a.ts': 'const a = 1\n' }, { 'a.ts': 'const a = BAD\n' })

    try {
      const run = lint()

      assert.equal(run.code, 1, run.output)
      assert.match(run.output, /src\/a\.ts\(1,1\): error TS1: const a = BAD/)
      assert.equal(readFileSync(join(baseWeb(fixture), 'runs.log'), 'utf8'), 'run\n')
    } finally {
      fixture.remove()
    }
  })

  test('a failure that was there before the unit passes with a note, wherever the unit moved it', () => {
    const { fixture, lint } = linted({ 'a.ts': 'const a = BAD\n' }, { 'a.ts': 'const b = 1\n\nconst a = BAD\n' })

    try {
      const run = lint()

      assert.equal(run.code, 0, run.output)
      assert.match(run.output, /already there before the unit of work/)
    } finally {
      fixture.remove()
    }
  })

  test('only the lines the unit added fail, and the base is run once for all the runs of the unit', () => {
    const { fixture, lint } = linted({ 'a.ts': 'const a = BAD\n' }, { 'a.ts': 'const a = BAD\n', 'b.ts': 'const b = BAD\n' })

    try {
      const [first, second] = [lint(), lint()]

      assert.equal(first.code, 1, first.output)
      assert.match(first.output, /Already failing before the unit of work/)
      assert.match(first.output, /src\/b\.ts: error TS1: const b = BAD/)
      assert.doesNotMatch(first.output, /const a = BAD/)
      assert.equal(second.output, first.output)
      assert.equal(readFileSync(join(baseWeb(fixture), 'runs.log'), 'utf8'), 'run\n')
      assert.equal(readFileSync(join(fixture.top, WEB, 'runs.log'), 'utf8'), 'run\nrun\n')
    } finally {
      fixture.remove()
    }
  })

  test('--each runs the command once per value, each with the scratch folder of the tree it runs on', () => {
    const fixture = unitFixture(
      { [`${WEB}/project.cjs`]: PROJECT, [`${WEB}/src/app.ts`]: 'BAD\n', [`${WEB}/src/test.ts`]: 'fine\n' },
      { [`${WEB}/src/test.ts`]: 'BAD\n' },
    )
    const command = ['node', 'project.cjs', 'src/{each}.ts', '{scratch}/{each}.info']

    try {
      const run = runInWeb(fixture, WHOLE_PROJECT, ['--each', 'app,test', '--', ...command])
      const scratch = join(unitDir(fixture), 'whole-project')
      const [end, base] = readdirSync(scratch).sort()

      assert.equal(run.code, 1, run.output)
      assert.match(run.output, /src\/test\.ts: error BAD/)
      assert.doesNotMatch(run.output, /src\/app\.ts: error BAD/)
      assert.equal(base, `${end}-base`)
      assert.deepEqual(readdirSync(join(scratch, end)).sort(), ['app.info', 'test.info'])
      assert.deepEqual(readdirSync(join(scratch, base)).sort(), ['app.info', 'test.info'])
    } finally {
      fixture.remove()
    }
  })

  test('checks of one unit that need the base at the same time each get it', async () => {
    const { fixture } = linted({ 'a.ts': 'const a = BAD\n' }, { 'a.ts': 'const a = BAD\n', 'b.ts': 'const b = BAD\n' })
    // The linter ignores its argument, which makes each of these a check of its own, with its own run on the base.
    const check = (name) =>
      execFileAsync(process.execPath, [WHOLE_PROJECT, '--', 'node_modules/.bin/lint', name], {
        cwd: join(fixture.top, WEB),
        env: fixture.env,
      }).catch((error) => error)

    try {
      const runs = await Promise.all(['one', 'two', 'three', 'four'].map(check))

      for (const run of runs) {
        assert.equal(run.code, 1, run.stderr)
        assert.match(run.stdout, /src\/b\.ts: error TS1: const b = BAD/)
        assert.doesNotMatch(run.stdout, /const a = BAD/)
      }

      assert.deepEqual(readdirSync(join(unitDir(fixture), 'trees')), [`${fixture.env.WEAVER_BASE_TREE}-apps_web`])
    } finally {
      fixture.remove()
    }
  })

  test('a command that cannot start fails the check, whatever the base would say', () => {
    const fixture = unitFixture({ [`${WEB}/src/a.ts`]: '1\n' }, { [`${WEB}/src/a.ts`]: '2\n' })

    try {
      const run = runInWeb(fixture, WHOLE_PROJECT, ['--', 'node_modules/.bin/absent'])

      assert.equal(run.code, 2, run.output)
      assert.match(run.output, /^node_modules\/\.bin\/absent did not start in /)
    } finally {
      fixture.remove()
    }
  })

  test('refuses an option it does not know and a missing command', () => {
    const fixture = unitFixture({ [`${WEB}/src/a.ts`]: '1\n' }, { [`${WEB}/src/a.ts`]: '2\n' })

    try {
      assert.equal(runInWeb(fixture, WHOLE_PROJECT, ['--all', '--', 'node', '-v']).code, 2)
      assert.match(runInWeb(fixture, WHOLE_PROJECT, ['node', '-v']).output, /usage:/)
    } finally {
      fixture.remove()
    }
  })
})
