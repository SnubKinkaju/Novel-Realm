import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { additions, inventory } from '../feature-design-symbols.mjs'

const load = (name) => readFileSync(new URL('./fixtures/feature-design/' + name + '.kt', import.meta.url), 'utf8')
const source = (body) => 'import androidx.compose.material3.Button\n' + body
const run = (body, path = 'Feature.kt') => inventory(source(body), path)

test('maps aliases, star imports, qualified multiline calls and native constructs to kit alternatives', () => {
  const found = inventory(load('RawFeature'), 'RawFeature.kt')
  assert.deepEqual(found.map((item) => item.symbol.split('.').at(-1)), [
    'Button', 'OutlinedButton', 'PullToRefreshBox', 'dp', 'dp', 'Dp', 'Color', 'Color', 'colorResource', 'RoundedCornerShape', 'dp',
  ])
  assert.equal(found[0].line, 12)
  assert.ok(found.every((item) => item.message.includes(' → ')))
})

test('ignores a local homonym, icon data, named kit calls and quoted or commented samples', () => {
  assert.deepEqual(inventory(load('KitFeature'), 'KitFeature.kt'), [])
})

test('counts duplicate calls independently after a file rename', () => {
  const before = run('fun read() { Button(); Button() }', 'Old.kt')
  const after = run('fun read() { Button(); Button(); Button() }', 'New.kt')
  assert.equal(additions(before, after).length, 1)
  assert.equal(additions(before, after)[0].file, 'New.kt')
  assert.deepEqual(additions(before, run('fun read() { Button(); Button() }', 'New.kt')), [])
})

test('moving an identical call to another function or changing its expression counts as new', () => {
  const before = run('fun edit() { Button(1) }\nfun read() { Button(2) }')
  const after = run('fun read() { Button(1) }')
  assert.equal(additions(before, after).length, 1)
  assert.equal(additions(before, run('fun read() { Button(3) }')).length, 1)
  assert.deepEqual(additions(before, run('fun read() {\n Button( 2 )\n}')), [])
})

test('sends ambiguous star imports to semantic review', () => {
  const found = inventory('import androidx.compose.material3.*\nimport other.controls.*\nfun edit() { Button() }', 'Sample.kt')
  assert.equal(found.length, 1)
  assert.equal(found[0].ambiguous, true)
})
