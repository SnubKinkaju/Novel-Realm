import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { commandChecker, commandsIn } from '../commands.mjs'
import { glyphFindings } from '../glyphs.mjs'
import { hardWrapFindings } from '../hard-wrap.mjs'

const everyLine = () => true
const lines = (findings) => findings.map((finding) => finding.line)

describe('M2 glyphs', () => {
  test('refuses emoji and icons, in prose and in code', () => {
    const text = 'Ready ✅\n\n```ts\nconst done = "✔"\n```\n'

    assert.deepEqual(lines(glyphFindings(text, everyLine)), [1, 4])
  })

  test('allows typography, plain arrows and glyphs quoted as inline code', () => {
    assert.deepEqual(glyphFindings('Acme® maps a → b, and `✅` is the check glyph.\n', everyLine), [])
  })

  test('refuses box drawing and ASCII art in a plain fence', () => {
    const text = '```\n+------+\n| api  |\n+------+\n```\n\n├─ src\n'

    assert.deepEqual(lines(glyphFindings(text, everyLine)), [2, 7])
  })

  test('checks only the changed lines', () => {
    assert.deepEqual(
      glyphFindings('Old ✅\nNew line\n', (line) => line === 2),
      [],
    )
  })
})

describe('M3 hard wraps', () => {
  test('refuses a paragraph, a list item or a quote continued on the next line', () => {
    const text = 'One paragraph\ncontinued here.\n\n- An item\n  continued.\n- Short item\n\n> A quote\n> continued.\n'

    assert.deepEqual(lines(hardWrapFindings(text, everyLine)), [1, 4, 8])
  })

  test('allows single-line blocks, setext headings, tables, callouts and code', () => {
    const text = 'Title\n=====\n\nOne line.\n\n| a | b |\n|---|---|\n\n> [!NOTE]\n> One line.\n\n```\nwrapped\ncode\n```\n'

    assert.deepEqual(hardWrapFindings(text, everyLine), [])
  })

  test('refuses a forced line break', () => {
    assert.deepEqual(lines(hardWrapFindings('Line with a break  \n\nNext.\n', everyLine)), [1])
  })

  test('reports a wrapped block only when one of its lines changed', () => {
    const text = 'One paragraph\ncontinued here.\n\nNew.\n'

    assert.deepEqual(
      hardWrapFindings(text, (line) => line === 4),
      [],
    )
    assert.deepEqual(lines(hardWrapFindings(text, (line) => line === 2)), [1])
  })
})

describe('M4 commands', () => {
  const files = {
    'apps/web/package.json': JSON.stringify({ scripts: { lint: 'eslint .' }, devDependencies: { vitest: '1' } }),
    'apps/web/package-lock.json': JSON.stringify({
      packages: {
        'node_modules/typescript': { bin: { tsc: 'bin/tsc' } },
        'node_modules/vitest/node_modules/esbuild': { bin: { esbuild: 'bin/esbuild' } },
      },
    }),
    'tools/tasks/stack/up': '#!/usr/bin/env bash\n',
    'tools/tasks/db/restore': '#!/usr/bin/env bash\n',
    'apps/web/scripts/check-a.mjs': '',
  }
  const exists = commandChecker((path) => files[path] ?? null)

  test('reads commands from inline code and shell fences, never from prose', () => {
    const text = 'Run `npm run lint`, then make sure it passes.\n\n```bash\nmise stack:up # start\n```\n'

    assert.deepEqual(
      commandsIn(text).map((found) => found.command),
      ['npm run lint', 'mise stack:up'],
    )
  })

  test('accepts the commands that exist', () => {
    for (const command of ['npm run lint', 'npx vitest', 'npx tsc', 'mise stack:up', 'mise run stack:up', 'mise install', 'mise tasks', 'node scripts/check-a.mjs']) {
      assert.equal(exists(command), null, command)
    }
  })

  test('reads the task of a mise command, not its arguments', () => {
    const text = 'Restore with `mise db:restore db/backups/example.dump`.\n'

    assert.deepEqual(
      commandsIn(text).map((found) => found.command),
      ['mise db:restore'],
    )
    assert.equal(exists('mise db:restore'), null)
  })

  test('refuses the commands that do not', () => {
    assert.match(exists('npm run lint:all') ?? '', /no "lint:all" script/)
    assert.match(exists('npx shadcn@latest') ?? '', /not installed/)
    assert.match(exists('npx esbuild') ?? '', /not installed/)
    assert.match(exists('npx vitest@3') ?? '', /pinned version/)
    assert.match(exists('mise stack:start') ?? '', /no mise task stack:start \(no tools\/tasks\/stack\/start\)/)
    assert.match(exists('make dev') ?? '', /no Makefile/)
    assert.match(exists('node scripts/missing.mjs') ?? '', /no apps\/web\/scripts\/missing.mjs/)
  })
})
