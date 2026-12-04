import assert from 'node:assert/strict'
import { existsSync } from 'node:fs'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { compareBuild, isExplained } from '../lib/build-failures.mjs'
import { WEB, installTools, unitDir } from './web.mjs'
import { runCheck, unitFixture } from './fixtures.mjs'

const WEB_BUILD = fileURLToPath(new URL('../checks/web-build.mjs', import.meta.url))
const BUDGET_FAILURE = 'bundle-budget FAILED:\n  - initial payload is 350.0 kB gzip over 3 chunks, budget is 300 kB'
const BUILD_FAILURE = '[vite:load-fallback] Could not load ./missing.css: ENOENT'
// vite, reduced to a build that leaves a page where it is told to, and fails when the source holds `broken.ts`.
const VITE = `const { existsSync, mkdirSync, writeFileSync } = require('node:fs')
const { join } = require('node:path')
const out = process.argv[process.argv.indexOf('--outDir') + 1]
if (existsSync('src/broken.ts')) {
  console.error(${JSON.stringify(BUILD_FAILURE)})
  process.exit(1)
}
mkdirSync(out, { recursive: true })
writeFileSync(join(out, 'index.html'), 'built')
`
// A check of the build the web client has in its scripts: it fails with the text of the file that speaks for it.
const buildCheck = (name) => `import { existsSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
if (!existsSync(join(process.argv[2], 'index.html'))) {
  console.error('${name}: no build found')
  process.exit(1)
}
if (existsSync('${name}.txt')) {
  console.error(readFileSync('${name}.txt', 'utf8'))
  process.exit(1)
}
console.log('${name} OK')
`

function built(base, head) {
  const inWeb = (files) => Object.fromEntries(Object.entries(files).map(([path, text]) => [`${WEB}/${path}`, text]))
  const scripts = { 'scripts/check-bundle-budget.mjs': buildCheck('bundle-budget') }
  const fixture = unitFixture(inWeb({ ...scripts, 'src/a.ts': '1\n', ...base }), inWeb({ 'src/a.ts': '2\n', ...head }))

  installTools(fixture, { vite: VITE })

  return { fixture, run: () => runCheck(fixture, WEB_BUILD, [], join(fixture.top, WEB)) }
}

describe('a failed build compared with the build of the base', () => {
  test('a failure no budget explains is the unit’s, whatever the base said', () => {
    assert.deepEqual(compareBuild(BUILD_FAILURE, BUDGET_FAILURE).failures, [{ kind: 'build', message: BUILD_FAILURE }])
    assert.deepEqual(compareBuild(BUILD_FAILURE, BUILD_FAILURE).failures, [{ kind: 'build', message: BUILD_FAILURE }])
    assert.equal(compareBuild('', BUDGET_FAILURE).failures[0].kind, 'build')
    assert.equal(isExplained(BUILD_FAILURE), false)
    assert.equal(isExplained(BUDGET_FAILURE), true)
  })

  test('a budget the unit crossed fails', () => {
    assert.deepEqual(compareBuild(BUDGET_FAILURE, ''), {
      failures: [{ kind: 'budget', message: 'initial payload is 350.0 kB gzip over 3 chunks, budget is 300 kB' }],
      notes: [],
    })
    assert.deepEqual(
      compareBuild('  - largest chunk index.js is 200.0 kB gzip, budget is 190 kB', BUDGET_FAILURE).failures.map(({ kind }) => kind),
      ['budget'],
    )
  })

  test('a budget crossed before the unit passes, and is a note when the unit grew it', () => {
    assert.deepEqual(compareBuild(BUDGET_FAILURE, BUDGET_FAILURE), { failures: [], notes: [] })
    assert.deepEqual(compareBuild(BUDGET_FAILURE.replace('350.0', '340.0'), BUDGET_FAILURE), { failures: [], notes: [] })

    const grown = compareBuild(BUDGET_FAILURE.replace('350.0', '360.0'), BUDGET_FAILURE)

    assert.deepEqual(grown.failures, [])
    assert.deepEqual(grown.notes, [
      'initial payload is 360.0 kB gzip over 3 chunks, budget is 300 kB; it was already 350 kB before the unit of work',
    ])
  })
})

describe('web-build', () => {
  test('a build within its budgets has no finding', () => {
    const { fixture, run } = built({}, {})

    try {
      const result = run()

      assert.equal(result.code, 0, result.stdout)
      assert.deepEqual(result.findings, [])
      assert.ok(existsSync(join(unitDir(fixture), 'dist/index.html')))
      assert.equal(existsSync(join(unitDir(fixture), 'dist-base')), false)
    } finally {
      fixture.remove()
    }
  })

  test('a budget the unit crossed holds it, once the base was built too', () => {
    const { fixture, run } = built({}, { 'bundle-budget.txt': BUDGET_FAILURE })

    try {
      assert.deepEqual(run().findings, [
        {
          rule: 'bundle-within-budget',
          file: 'apps/web/bundle-budget.json',
          message: 'initial payload is 350.0 kB gzip over 3 chunks, budget is 300 kB',
        },
      ])
      assert.ok(existsSync(join(unitDir(fixture), 'dist-base/index.html')))
    } finally {
      fixture.remove()
    }
  })

  test('a budget crossed before the unit is listed for the owner when the unit grew it', () => {
    const { fixture, run } = built(
      { 'bundle-budget.txt': BUDGET_FAILURE },
      { 'bundle-budget.txt': BUDGET_FAILURE.replace('350.0', '360.0') },
    )

    try {
      const result = run()

      assert.equal(result.code, 0, result.stdout)
      assert.deepEqual(
        result.findings.map(({ rule, file }) => [rule, file]),
        [['bundle-growth-flagged', 'apps/web/bundle-budget.json']],
      )
      assert.match(result.findings[0].message, /is 360\.0 kB gzip.*; it was already 350 kB before the unit of work/)
    } finally {
      fixture.remove()
    }
  })

  test('a build that fails holds the unit without a build of the base', () => {
    const { fixture, run } = built({}, { 'src/broken.ts': '1\n' })

    try {
      assert.deepEqual(run().findings, [{ rule: 'web-builds', file: 'apps/web/vite.config.ts', message: BUILD_FAILURE }])
      assert.equal(existsSync(join(unitDir(fixture), 'trees')), false)
    } finally {
      fixture.remove()
    }
  })

  test('a budget check that fails without naming a budget holds the unit as a failed build', () => {
    const { fixture, run } = built({}, { 'bundle-budget.txt': 'bundle-budget: no build found at dist' })

    try {
      assert.deepEqual(
        run().findings.map(({ rule }) => rule),
        ['web-builds'],
      )
      assert.equal(existsSync(join(unitDir(fixture), 'trees')), false)
    } finally {
      fixture.remove()
    }
  })
})
