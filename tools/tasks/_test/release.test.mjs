// Tests of the version and notes of a release (tools/tasks/_lib/release.mjs), on commits written here: no git.
//
//   node --test tools/tasks/_test/release.test.mjs        (mise tools:test runs it)
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { bumpOf, nextVersion, parseCommit, releaseNotes } from '../_lib/release.mjs'

const commit = (subject, body = '') => parseCommit({ hash: 'abcdef1234567890', subject, body })

test('a header with a type, a scope and a description is parsed', () => {
  assert.deepEqual(commit('feat(web): add the shelving menu'), {
    hash: 'abcdef1234567890',
    type: 'feat',
    scope: 'web',
    breaking: false,
    description: 'add the shelving menu',
  })
})

test('a header that is not a Conventional Commit is dropped', () => {
  assert.equal(commit('Merge branch main'), null)
})

test('a bang or a BREAKING CHANGE footer marks a breaking change', () => {
  assert.equal(commit('feat(api)!: remove OAuth').breaking, true)
  assert.equal(commit('refactor(api): remove OAuth', 'BREAKING CHANGE: the Google sign-in is gone').breaking, true)
})

test('the bump is major for a breaking change, minor for a feature, patch otherwise', () => {
  assert.equal(bumpOf([commit('fix: a'), commit('feat!: b')]), 'major')
  assert.equal(bumpOf([commit('fix: a'), commit('feat(web): b')]), 'minor')
  assert.equal(bumpOf([commit('fix: a'), commit('chore: b')]), 'patch')
})

test('the next version resets the parts below the bumped one', () => {
  assert.equal(nextVersion('1.2.3', 'major'), '2.0.0')
  assert.equal(nextVersion('1.2.3', 'minor'), '1.3.0')
  assert.equal(nextVersion('1.2.3', 'patch'), '1.2.4')
})

test('an unknown bump is refused', () => {
  assert.throws(() => nextVersion('1.2.3', 'huge'), /unknown bump "huge"/)
})

test('the notes list the breaking changes first, then the features, fixes and performance changes', () => {
  const notes = releaseNotes(
    [commit('fix(app): keep the scroll'), commit('chore: tidy'), commit('feat(web): add a menu'), commit('feat!: drop v1')],
    { first: false },
  )

  assert.equal(
    notes,
    [
      '### Breaking changes',
      '',
      '- drop v1 (abcdef1)',
      '',
      '### Features',
      '',
      '- **web:** add a menu (abcdef1)',
      '',
      '### Fixes',
      '',
      '- **app:** keep the scroll (abcdef1)',
      '',
    ].join('\n'),
  )
})

test('notes without a listed change say that the release is maintenance only', () => {
  assert.equal(releaseNotes([commit('chore: tidy')], { first: false }), 'Maintenance only: no feature, fix or performance change.\n')
})

test('the first release does not list the whole history', () => {
  assert.equal(releaseNotes([commit('feat: a')], { first: true }), 'The first release built by the Release workflow.\n')
})
