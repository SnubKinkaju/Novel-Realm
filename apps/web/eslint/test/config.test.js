// A block of eslint.config.js that names a path stops applying without a sound when that file moves, and the rule it
// carried goes with it. Every path the config names under the web client's own folders must still match a file. Generic
// globs such as **/*.ts name no place, so they are left out.
import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import path from 'node:path'
import { test } from 'node:test'
import { fileURLToPath } from 'node:url'
import config from '../../eslint.config.js'

const WEB = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const PLACES = /^!?(?:src|__tests__|e2e|scripts)\//
// Tool output the config names before a file exists: the types generated from the API's OpenAPI document.
const GENERATED = new Set(['src/lib/api/schema.d.ts'])

const listed = (...options) =>
  execFileSync('git', ['ls-files', ...options], { cwd: WEB, encoding: 'utf8' })
    .split('\n')
    .filter(Boolean)
// Untracked files count, so a file created with its block passes before it is staged; a deleted file does not, even
// before its deletion is staged.
const liveFiles = (all, deleted) => all.filter((file) => !deleted.includes(file))
const files = liveFiles(listed('--cached', '--others', '--exclude-standard'), listed('--deleted'))

// ESLint reads a bare folder as a pattern only in a global ignore, a block that holds nothing but its ignores.
const globalIgnore = (block) => Object.keys(block).every((key) => key === 'ignores' || key === 'name')

/** The places a flat config names, and those of them that match none of the files. */
function namedPlaces(blocks, tree) {
  const named = blocks.flatMap((block) => [
    ...(block.files ?? []).flat().map((pattern) => ({ pattern, folder: false })),
    ...(block.ignores ?? []).map((pattern) => ({ pattern, folder: globalIgnore(block) })),
  ])
  const places = named.filter(({ pattern }) => typeof pattern === 'string' && PLACES.test(pattern))
  const matches = ({ pattern, folder }) => {
    const glob = pattern.replace(/^!/, '').replace(/\/$/, '')

    return GENERATED.has(glob) || tree.some((file) => path.matchesGlob(file, glob) || (folder && path.matchesGlob(file, `${glob}/**`)))
  }

  return { places, dead: [...new Set(places.filter((place) => !matches(place)).map(({ pattern }) => pattern))] }
}

test('every path eslint.config.js names still matches a file', () => {
  assert.deepEqual(namedPlaces(config, files).dead, [])
})

test('the config names places, so the check above is not vacuous', () => {
  assert.ok(namedPlaces(config, files).places.length > 0)
})

test('a folder names its files only in a global ignore, as ESLint reads it', () => {
  const tree = ['src/lib/diagnostics/diagnostics.ts', 'src/modules/login/ui/login-form.tsx']

  assert.deepEqual(namedPlaces([{ files: ['src/modules/login/ui'] }], tree).dead, ['src/modules/login/ui'])
  assert.deepEqual(namedPlaces([{ files: ['src/**/*.ts'], ignores: ['src/lib/diagnostics'] }], tree).dead, ['src/lib/diagnostics'])
  assert.deepEqual(namedPlaces([{ ignores: ['src/lib/diagnostics/'] }], tree).dead, [])
  assert.deepEqual(namedPlaces([{ name: 'generated', ignores: ['src/**/diagnostics/'] }], tree).dead, [])
  assert.deepEqual(namedPlaces([{ ignores: ['src/lib/nowhere/'] }], tree).dead, ['src/lib/nowhere/'])
})

test('a file deleted but not yet staged no longer counts', () => {
  assert.deepEqual(liveFiles(['src/kept.ts', 'src/gone.ts'], ['src/gone.ts']), ['src/kept.ts'])
})
