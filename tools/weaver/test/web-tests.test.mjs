import assert from 'node:assert/strict'
import { existsSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { webScope, flakyFiles, vitestArgs } from '../lib/web-tests.mjs'
import { WEB, installTools, runInWeb, unitDir } from './web.mjs'
import { unitFixture } from './fixtures.mjs'

const WEB_TESTS = fileURLToPath(new URL('../checks/web-tests.mjs', import.meta.url))
const TIMEOUT = ' FAIL  |unit| __tests__/unit/slow.test.ts > renders\nError: Test timed out in 5000ms.\n'
// vitest, reduced to what the check does with it: it records its arguments in `calls.jsonl`, writes a coverage report
// where it is told to, and fails with the text of `together.txt`, or of `alone.txt` when it runs with two workers.
const VITEST = `const { appendFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } = require('node:fs')
const { join } = require('node:path')
const args = process.argv.slice(2)
const reports = args.find((arg) => arg.startsWith('--coverage.reportsDirectory='))?.split('=')[1]
const said = args.includes('--maxWorkers=2') ? 'alone.txt' : 'together.txt'
appendFileSync('calls.jsonl', JSON.stringify(args) + '\\n')
if (reports) {
  mkdirSync(reports, { recursive: true })
  writeFileSync(join(reports, 'coverage-final.json'), '{}')
}
if (existsSync(said)) {
  process.stdout.write(readFileSync(said))
  process.exit(1)
}
console.log('Test Files  1 passed')
`

const file = (status, path) => ({ status, path: `${WEB}/${path}`, oldPath: `${WEB}/${path}`, added: [] })

function tested(base, head) {
  const inWeb = (files) => Object.fromEntries(Object.entries(files).map(([path, text]) => [`${WEB}/${path}`, text]))
  const fixture = unitFixture(inWeb(base), inWeb(head))
  const calls = join(fixture.top, WEB, 'calls.jsonl')

  installTools(fixture, { vitest: VITEST })

  return {
    fixture,
    run: () => runInWeb(fixture, WEB_TESTS),
    calls: () => (existsSync(calls) ? readFileSync(calls, 'utf8').trim().split('\n').map(JSON.parse) : []),
  }
}

describe('the code of the web client in a unit', () => {
  test('is its TypeScript still there, named from the web client; the sources are the part under src', () => {
    const scope = webScope(
      [
        file('M', 'src/lib/format.ts'),
        file('A', '__tests__/unit/format.test.tsx'),
        file('M', 'src/vite-env.d.ts'),
        file('M', 'package.json'),
        { status: 'R', path: `${WEB}/src/new.ts`, oldPath: `${WEB}/src/old.ts`, added: [] },
        { status: 'M', path: 'apps/api/src/app.ts', oldPath: 'apps/api/src/app.ts', added: [] },
      ],
      WEB,
    )

    assert.deepEqual(scope, {
      codeFiles: ['src/lib/format.ts', '__tests__/unit/format.test.tsx', 'src/new.ts'],
      sourceFiles: ['src/lib/format.ts', 'src/new.ts'],
      deletesCode: false,
    })
  })

  test('a deleted file is not run, and says that code was deleted unless it only declares types', () => {
    assert.deepEqual(webScope([file('D', 'src/gone.ts')], WEB), { codeFiles: [], sourceFiles: [], deletesCode: true })
    assert.equal(webScope([file('D', 'src/gone.d.ts'), file('D', 'README.md')], WEB).deletesCode, false)
  })
})

describe('the vitest run of a unit', () => {
  const common = [
    '--passWithNoTests',
    '--maxWorkers=50%',
    '--coverage',
    '--coverage.reportOnFailure',
    '--coverage.reportsDirectory=/unit/coverage',
    '--coverage.reporter=json',
    '--coverage.thresholds.lines=0',
    '--coverage.thresholds.functions=0',
    '--coverage.thresholds.branches=0',
    '--coverage.thresholds.statements=0',
  ]

  test('runs the tests related to the changed code and measures the changed sources', () => {
    const scope = { codeFiles: ['src/a.ts', '__tests__/a.test.ts'], sourceFiles: ['src/a.ts'], deletesCode: false }

    assert.deepEqual(vitestArgs(scope, '/unit/coverage'), [
      'related',
      'src/a.ts',
      '__tests__/a.test.ts',
      '--run',
      ...common,
      '--coverage.include=src/a.ts',
    ])
  })

  test('runs every test when code was deleted, and measures nothing when no source changed', () => {
    const scope = { codeFiles: ['__tests__/a.test.ts'], sourceFiles: [], deletesCode: true }

    assert.deepEqual(vitestArgs(scope, '/unit/coverage'), ['run', ...common, '--coverage.include=__none__'])
  })
})

describe('the tests that failed for the load of the machine', () => {
  test('are the files of a run in which tests only timed out, each once', () => {
    const output = `${TIMEOUT} FAIL  |unit| __tests__/unit/slow.test.ts > renders again\nError: Test timed out in 5000ms.\n`

    assert.deepEqual(flakyFiles(output), ['__tests__/unit/slow.test.ts'])
  })

  test('are none when the run shows a failure of another kind, or no timeout', () => {
    assert.deepEqual(flakyFiles(`${TIMEOUT} FAIL  |unit| __tests__/unit/sum.test.ts > adds\nAssertionError: expected 1 to be 2\n`), [])
    assert.deepEqual(flakyFiles(`${TIMEOUT}TypeError: undefined is not a function\n`), [])
    assert.deepEqual(flakyFiles(' FAIL  |unit| __tests__/unit/sum.test.ts > adds\n'), [])
  })
})

describe('web-tests', () => {
  test('runs the tests related to the changed code and leaves the coverage in the folder of the unit', () => {
    const { fixture, run, calls } = tested({ 'src/a.ts': '1\n', 'README.md': 'a\n' }, { 'src/a.ts': '2\n', 'README.md': 'b\n' })

    try {
      const result = run()
      const coverage = join(unitDir(fixture), 'coverage')

      assert.equal(result.code, 0, result.output)
      assert.match(result.output, /1 passed/)
      assert.deepEqual(calls()[0].slice(0, 3), ['related', 'src/a.ts', '--run'])
      assert.ok(calls()[0].includes(`--coverage.reportsDirectory=${coverage}`))
      assert.ok(existsSync(join(coverage, 'coverage-final.json')))
    } finally {
      fixture.remove()
    }
  })

  test('runs every test when the unit deleted code', () => {
    const { fixture, run, calls } = tested({ 'src/a.ts': '1\n', 'src/gone.ts': '1\n' }, { 'src/a.ts': '2\n', 'src/gone.ts': null })

    try {
      assert.equal(run().code, 0)
      assert.equal(calls()[0][0], 'run')
    } finally {
      fixture.remove()
    }
  })

  test('runs nothing for a unit that changed no code of the web client', () => {
    const { fixture, run, calls } = tested({ 'README.md': 'a\n' }, { 'README.md': 'b\n' })

    try {
      const result = run()

      assert.equal(result.code, 0, result.output)
      assert.match(result.output, /changed no code of the web client/)
      assert.deepEqual(calls(), [])
    } finally {
      fixture.remove()
    }
  })

  test('runs again, alone, the tests that only timed out, and passes with a note when they pass', () => {
    const { fixture, run, calls } = tested({ 'src/a.ts': '1\n', 'together.txt': TIMEOUT }, { 'src/a.ts': '2\n' })

    try {
      const result = run()

      assert.equal(result.code, 0, result.output)
      assert.match(result.output, /pass: __tests__\/unit\/slow\.test\.ts timed out among the other checks and passed alone/)
      assert.deepEqual(calls()[1], ['run', '--maxWorkers=2', '__tests__/unit/slow.test.ts'])
    } finally {
      fixture.remove()
    }
  })

  test('fails when a test that timed out fails alone too', () => {
    const { fixture, run, calls } = tested({ 'src/a.ts': '1\n', 'together.txt': TIMEOUT, 'alone.txt': TIMEOUT }, { 'src/a.ts': '2\n' })

    try {
      const result = run()

      assert.equal(result.code, 1, result.output)
      assert.match(result.output, /Test timed out/)
      assert.equal(calls().length, 2)
    } finally {
      fixture.remove()
    }
  })

  test('does not run again a failure of another kind', () => {
    const failure = ' FAIL  |unit| __tests__/unit/sum.test.ts > adds\nAssertionError: expected 1 to be 2\n'
    const { fixture, run, calls } = tested({ 'src/a.ts': '1\n', 'together.txt': failure }, { 'src/a.ts': '2\n' })

    try {
      const result = run()

      assert.equal(result.code, 1, result.output)
      assert.match(result.output, /AssertionError/)
      assert.equal(calls().length, 1)
    } finally {
      fixture.remove()
    }
  })
})
