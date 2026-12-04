import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { WEB, installTools, runInWeb } from './web.mjs'
import { callFixture } from './fixtures.mjs'

const WEB_LINT = fileURLToPath(new URL('../warnings/web-lint.mjs', import.meta.url))
const FILE = 'src/a.ts'
// ESLint reduced to what the warning reads of it: it lints the text on its standard input, line by line, and keeps how
// it was started.
const ESLINT = `const { appendFileSync } = require('node:fs')
const args = process.argv.slice(2)
let text = ''

process.stdin.on('data', (chunk) => (text += chunk))
process.stdin.on('end', () => {
  appendFileSync(__filename + '.calls', JSON.stringify({ args, singleRun: process.env.TSESTREE_SINGLE_RUN ?? null }) + '\\n')

  if (text.includes('CRASH')) {
    console.log('Oops! Something went wrong! :(')
    process.exit(2)
  }

  const messages = text.split('\\n').flatMap((line, index) => {
    if (line.includes('BAD')) return [{ ruleId: 'no-bad', message: 'bad: ' + line.trim(), line: index + 1, column: 7 }]
    if (line.includes('FIXABLE')) return [{ ruleId: 'spacing', message: 'spacing', line: index + 1, column: 1, fix: { range: [0, 0], text: '' } }]
    if (line.includes('BROKEN')) return [{ ruleId: null, message: 'Parsing error', line: index + 1, column: 3 }]

    return []
  })

  console.log(JSON.stringify([{ filePath: args[args.indexOf('--stdin-filename') + 1], messages }]))
  process.exitCode = messages.length > 0 ? 1 : 0
})
`

function warned(committed, call, files = Object.keys(call)) {
  const inWeb = (tree) => Object.fromEntries(Object.entries(tree).map(([path, text]) => [`${WEB}/${path}`, text]))
  const fixture = callFixture({ committed: inWeb(committed), call: inWeb(call) })

  try {
    installTools(fixture, { eslint: ESLINT })

    const run = runInWeb(fixture, WEB_LINT, files)
    const calls = readFileSync(join(fixture.top, WEB, 'node_modules/.bin/eslint.calls'), 'utf8')
      .trim()
      .split('\n')
      .map((line) => JSON.parse(line))

    return { ...run, calls }
  } finally {
    fixture.remove()
  }
}

describe('the lint of the web client, right after a call', () => {
  test('a call that adds no problem says nothing, and its file is linted once, as the text it now holds', () => {
    const run = warned({ [FILE]: 'const a = 1\n' }, { [FILE]: 'const a = 1\nconst b = 2\n' })

    assert.deepEqual([run.code, run.output], [0, ''])
    assert.deepEqual(run.calls, [{ args: ['--stdin', '--stdin-filename', FILE, '--format', 'json'], singleRun: 'false' }])
  })

  test('only what the call added is told, by its place from the repository root, and what --fix repairs is left out', () => {
    const run = warned({ [FILE]: 'const a = BAD\n' }, { [FILE]: 'const a = BAD\nFIXABLE\nconst b = BAD too\n' })

    assert.equal(run.code, 1)
    assert.equal(run.output, 'apps/web/src/a.ts:3:7  no-bad  bad: const b = BAD too\n')
    assert.equal(run.calls.length, 2, 'the file is linted again as it was before the call')
  })

  test('a problem the call only moved is not new, and the same problem written once more is', () => {
    const run = warned({ [FILE]: 'BAD\n' }, { [FILE]: '\n\nBAD\nBAD\n' })

    assert.equal(run.output, 'apps/web/src/a.ts:4:7  no-bad  bad: BAD\n')
  })

  test('a file the call created is told whole, and an error that has no rule is told as an error', () => {
    const run = warned({}, { 'src/new.ts': 'BROKEN\nconst a = BAD\n' })

    assert.equal(run.code, 1)
    assert.equal(
      run.output,
      'apps/web/src/new.ts:1:3  error  Parsing error\napps/web/src/new.ts:2:7  no-bad  bad: const a = BAD\n',
    )
    assert.equal(run.calls.length, 1, 'nothing was there before')
  })

  test('a lint that gives no report says nothing, and a file that could not be linted as it was is told whole', () => {
    const crashed = warned({ [FILE]: 'const a = 1\n' }, { [FILE]: 'CRASH\n' })
    const unknown = warned({ [FILE]: 'CRASH\nconst a = BAD\n' }, { [FILE]: 'const a = BAD\n' })

    assert.deepEqual([crashed.code, crashed.output], [0, ''])
    assert.equal(unknown.output, 'apps/web/src/a.ts:1:7  no-bad  bad: const a = BAD\n')
  })

  test('a call that changed many files is told of its first five', () => {
    const files = Object.fromEntries(['a', 'b', 'c', 'd', 'e', 'f', 'g'].map((name) => [`src/${name}.ts`, `const ${name} = BAD\n`]))
    const run = warned({}, files)

    assert.equal(run.output.trim().split('\n').length, 5)
    assert.equal(run.calls.length, 5)
  })
})
