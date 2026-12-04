import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { WEB, installTools, runInWeb, unitDir } from './web.mjs'
import { unitFixture } from './fixtures.mjs'

const WEB_DUPLICATION = fileURLToPath(new URL('../checks/web-duplication.mjs', import.meta.url))
// jscpd, reduced to the files of `src` that say CLONE: `--update-baseline` writes their names to the baseline and
// leaves a line in `scans.log`, `--fail-on-new-clones` fails for a name the baseline does not have. It refuses a
// configuration that says BROKEN.
const JSCPD = `const { appendFileSync, readFileSync, readdirSync, writeFileSync } = require('node:fs')
const at = (flag) => process.argv[process.argv.indexOf(flag) + 1]
const clones = readdirSync('src').filter((name) => readFileSync('src/' + name, 'utf8').includes('CLONE'))
if (readFileSync(at('--config'), 'utf8').includes('BROKEN')) {
  console.error('jscpd: the configuration is not valid')
  process.exit(1)
}
if (process.argv.includes('--update-baseline')) {
  appendFileSync('scans.log', 'scan\\n')
  writeFileSync(at('--baseline'), JSON.stringify(clones))
  process.exit(0)
}
const known = JSON.parse(readFileSync(at('--baseline'), 'utf8'))
const added = clones.filter((name) => !known.includes(name))
for (const name of added) console.log('Clone found: src/' + name)
process.exit(process.argv.includes('--fail-on-new-clones') && added.length > 0 ? 1 : 0)
`

function scanned(base, head) {
  const inWeb = (files) => Object.fromEntries(Object.entries(files).map(([path, text]) => [`${WEB}/${path}`, text]))
  const fixture = unitFixture(inWeb({ '.jscpd.json': '{}\n', 'src/a.ts': 'CLONE\n', ...base }), inWeb(head))

  installTools(fixture, { jscpd: JSCPD })

  return { fixture, run: () => runInWeb(fixture, WEB_DUPLICATION) }
}

describe('web-duplication', () => {
  test('a clone that was there before the unit does not fail it', () => {
    const { fixture, run } = scanned({}, { 'src/c.ts': 'unrelated\n' })

    try {
      const result = run()

      assert.equal(result.code, 0, result.output)
      assert.equal(readFileSync(join(unitDir(fixture), 'jscpd', `${fixture.env.WEAVER_BASE_TREE}.json`), 'utf8'), '["a.ts"]')
    } finally {
      fixture.remove()
    }
  })

  test('a clone the unit added fails it, and the base is scanned once for all the runs of the unit', () => {
    const { fixture, run } = scanned({}, { 'src/d.ts': 'CLONE\n' })

    try {
      const [first, second] = [run(), run()]

      assert.equal(first.code, 1, first.output)
      assert.equal(first.output, 'Clone found: src/d.ts\n')
      assert.equal(second.output, first.output)
      assert.equal(readFileSync(join(unitDir(fixture), 'trees', `${fixture.env.WEAVER_BASE_TREE}-apps_web`, WEB, 'scans.log'), 'utf8'), 'scan\n')
    } finally {
      fixture.remove()
    }
  })

  test('fails when the base cannot be scanned', () => {
    const { fixture, run } = scanned({ '.jscpd.json': 'BROKEN\n' }, { '.jscpd.json': '{}\n', 'src/c.ts': 'unrelated\n' })

    try {
      const result = run()

      assert.equal(result.code, 1, result.output)
      assert.match(result.output, /the base scan failed:\njscpd: the configuration is not valid/)
    } finally {
      fixture.remove()
    }
  })
})
