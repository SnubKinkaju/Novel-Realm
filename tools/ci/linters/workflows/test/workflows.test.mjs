import assert from 'node:assert/strict'
import { execFileSync, spawnSync } from 'node:child_process'
import { mkdirSync, mkdtempSync, rmSync, symlinkSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { readYaml, textOf, valueAt } from '../workflow-yaml.mjs'

const HERE = dirname(fileURLToPath(import.meta.url))
const LINTER = join(HERE, '..', 'check-workflows.mjs')
const IDENTITY = ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false']
const CHECKOUT = 'actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1'
const WORKFLOW = '.github/workflows/hello.yml'
const ACTION = '.github/actions/greet/action.yml'
const TOOLS_INSTALLED = ['jactionlint', 'zizmor'].every((name) => spawnSync('mise', ['which', name], { cwd: HERE }).status === 0)

const GOOD_WORKFLOW = `# Says hello.
name: Hello

on:
  pull_request:
    branches: [main]
  push:
    branches: [main]

permissions: {}

concurrency:
  group: hello-\${{ github.event.pull_request.number || github.ref }}
  cancel-in-progress: \${{ github.event_name == 'pull_request' }}

defaults:
  run:
    shell: bash

jobs:
  hello:
    name: Hello
    runs-on: ubuntu-latest
    timeout-minutes: 5
    permissions:
      contents: read
    steps:
      - uses: ${CHECKOUT}
        with:
          persist-credentials: false

      - uses: $/.github/actions/greet

      - name: Greet
        env:
          ACTOR: \${{ github.actor }}
        run: |
          echo "Hello, \${ACTOR}."
`

const GOOD_ACTION = `name: 'Greet'
description: 'Says hello'

runs:
  using: composite
  steps:
    - name: Greet
      shell: bash
      run: echo hello
`

function write(top, files) {
  for (const [path, text] of Object.entries(files)) {
    if (text === null) {
      rmSync(join(top, path), { force: true })
      continue
    }

    mkdirSync(dirname(join(top, path)), { recursive: true })
    writeFileSync(join(top, path), text)
  }
}

/**
 * The result of the linter on a repository whose last commit holds `base`, with `head` written over it in the working
 * tree. `trees` judges the two trees, as Weaver gives them; `env` replaces the environment.
 */
function run(base, head, { trees = false, env = process.env, rules = /^W/ } = {}) {
  const top = mkdtempSync(join(tmpdir(), 'workflows-check-'))
  const git = (args) => execFileSync('git', ['-C', top, ...IDENTITY, ...args], { encoding: 'utf8' }).trim()

  try {
    git(['init', '-q'])
    write(top, base)
    git(['add', '-A'])
    git(['commit', '-q', '--allow-empty', '-m', 'base'])

    const baseTree = git(['rev-parse', 'HEAD^{tree}'])

    write(top, head)

    let range = ['--base', 'HEAD']

    if (trees) {
      git(['add', '-A'])
      range = ['--base', baseTree, '--head', git(['write-tree'])]
    }

    const result = spawnSync(process.execPath, [LINTER, ...range, '--json'], { cwd: top, encoding: 'utf8', env })
    const parsed = JSON.parse(result.stdout.trim().split('\n').at(-1))
    const pick = (list) => list.filter(({ rule }) => rules.test(rule)).map(({ rule, file, line }) => `${rule} ${file}:${line ?? 1}`)

    return { failures: pick(parsed.failures), review: pick(parsed.review), status: result.status }
  } finally {
    rmSync(top, { recursive: true, force: true })
  }
}

const failures = (head, base = {}) => run(base, head).failures

describe('workflow-yaml', () => {
  test('reads mappings, compact sequences, flow collections, block scalars and comments', () => {
    const root = readYaml(['on:', '  push:', '    branches: [main, "release"]', 'list:', '- a', '- b: c', '  d: e', 'run: |', '  echo a', '', '  echo b', 'uses: x@y # v1', 'empty: {}', ''].join('\n'))

    assert.deepEqual(valueAt(root, 'on', 'push', 'branches').items.map(textOf), ['main', 'release'])
    assert.equal(valueAt(root, 'list').items.length, 2)
    assert.equal(textOf(valueAt(valueAt(root, 'list').items[1], 'd')), 'e')
    assert.equal(textOf(valueAt(root, 'run')), 'echo a\n\necho b')
    assert.equal(valueAt(root, 'run').line, 9)
    assert.equal(valueAt(root, 'uses').comment, 'v1')
    assert.equal(valueAt(root, 'empty').entries.size, 0)
  })
})

describe('check-workflows conventions', () => {
  test('passes a workflow and a composite action that follow them', () => {
    assert.deepEqual(run({}, { [WORKFLOW]: GOOD_WORKFLOW, [ACTION]: GOOD_ACTION }), { failures: [], review: [], status: 0 })
  })

  test('fails a workflow without `permissions: {}` at its top', () => {
    assert.deepEqual(failures({ [WORKFLOW]: GOOD_WORKFLOW.replace('permissions: {}', 'permissions:\n  contents: read') }), [`W1 ${WORKFLOW}:10`])
    assert.deepEqual(failures({ [WORKFLOW]: GOOD_WORKFLOW.replace('permissions: {}\n', '') }), [`W1 ${WORKFLOW}:1`])
  })

  test('fails a run step outside bash, in a workflow and in a composite action', () => {
    const noDefaults = GOOD_WORKFLOW.replace('defaults:\n  run:\n    shell: bash\n\n', '')

    assert.deepEqual(failures({ [WORKFLOW]: noDefaults }), [`W2 ${WORKFLOW}:33`])
    assert.deepEqual(failures({ [WORKFLOW]: noDefaults.replace('    runs-on:', '    defaults:\n      run:\n        shell: bash\n    runs-on:') }), [])
    assert.deepEqual(failures({ [ACTION]: GOOD_ACTION.replace('shell: bash', 'shell: sh') }), [`W2 ${ACTION}:9`])
    assert.deepEqual(failures({ [ACTION]: GOOD_ACTION.replace('      shell: bash\n', '') }), [`W2 ${ACTION}:8`])
  })

  test('fails `pull_request_target`, as a key or in a list', () => {
    assert.deepEqual(failures({ [WORKFLOW]: GOOD_WORKFLOW.replace('  push:', '  pull_request_target:\n  push:') }), [`W3 ${WORKFLOW}:7`])
    assert.deepEqual(failures({ [WORKFLOW]: GOOD_WORKFLOW.replace(/on:\n(.*\n){4}/, 'on: [pull_request_target]\n') }), [`W3 ${WORKFLOW}:4`])
  })

  test('fails an action not pinned to a SHA with its version, and a local action not called through `$/`', () => {
    const pinned = (uses) => failures({ [WORKFLOW]: GOOD_WORKFLOW.replace(CHECKOUT, uses) })

    assert.deepEqual(pinned('actions/checkout@v7'), [`W4 ${WORKFLOW}:28`])
    assert.deepEqual(pinned('actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1'), [`W4 ${WORKFLOW}:28`])
    assert.deepEqual(pinned('docker://alpine:3.22'), [`W4 ${WORKFLOW}:28`])
    assert.deepEqual(pinned(`docker://alpine@sha256:${'a'.repeat(64)}`), [])
    assert.deepEqual(failures({ [WORKFLOW]: GOOD_WORKFLOW.replace('$/.github/actions/greet', './.github/actions/greet') }), [`W5 ${WORKFLOW}:32`])
  })

  test('asks a pull request workflow for a concurrency group, and never cancels the runs on push', () => {
    const noConcurrency = GOOD_WORKFLOW.replace(/concurrency:\n(.*\n){2}\n/, '')

    assert.deepEqual(failures({ [WORKFLOW]: noConcurrency }), [`W6 ${WORKFLOW}:4`])
    assert.deepEqual(failures({ [WORKFLOW]: GOOD_WORKFLOW.replace(/cancel-in-progress: .*/, 'cancel-in-progress: true') }), [`W7 ${WORKFLOW}:14`])
  })

  test('fails a `${{ }}` written inside a script, on its own line', () => {
    const script = GOOD_WORKFLOW.replace('echo "Hello, ${ACTOR}."', 'echo "Hello."\n          echo "${{ github.actor }}"')

    assert.deepEqual(failures({ [WORKFLOW]: script }), [`W8 ${WORKFLOW}:39`])
  })
})

describe('check-workflows on a change', () => {
  test('fails only what the change adds, not what the base already had', () => {
    const old = GOOD_WORKFLOW.replace('permissions: {}', 'permissions:\n  contents: read')

    assert.deepEqual(failures({ [WORKFLOW]: old.replace('name: Hello\n', 'name: Hello again\n') }, { [WORKFLOW]: old }), [])
    assert.deepEqual(failures({ [WORKFLOW]: old.replace('echo "Hello', 'echo "${{ github.sha }}"\n          echo "Hello') }, { [WORKFLOW]: old }), [`W8 ${WORKFLOW}:39`])
  })

  test('runs nothing when the change touches nothing under .github/', () => {
    const old = { [WORKFLOW]: GOOD_WORKFLOW.replace('permissions: {}\n', '') }

    assert.deepEqual(run(old, { 'README.md': 'Hello.\n' }, { rules: /./ }), { failures: [], review: [], status: 0 })
  })

  test('reads the two trees Weaver gives it', () => {
    assert.deepEqual(run({ [WORKFLOW]: GOOD_WORKFLOW }, { [WORKFLOW]: GOOD_WORKFLOW.replace(CHECKOUT, 'actions/checkout@v7') }, { trees: true }).failures, [`W4 ${WORKFLOW}:28`])
  })

  test('lists the missing tools for review and still checks the conventions', () => {
    const bin = mkdtempSync(join(tmpdir(), 'workflows-bin-'))

    try {
      symlinkSync(execFileSync('sh', ['-c', 'command -v git'], { encoding: 'utf8' }).trim(), join(bin, 'git'))

      const result = run({}, { [WORKFLOW]: GOOD_WORKFLOW.replace('permissions: {}\n', '') }, { env: { HOME: process.env.HOME, PATH: bin }, rules: /./ })

      assert.deepEqual(result.failures, [`W1 ${WORKFLOW}:1`])
      assert.deepEqual(result.review, ['T0 .github:1', 'T0 .github:1'])
    } finally {
      rmSync(bin, { recursive: true, force: true })
    }
  })
})

describe('check-workflows with jactionlint and zizmor', { skip: !TOOLS_INSTALLED && 'jactionlint or zizmor is not installed' }, () => {
  test('passes the workflows that follow the conventions', () => {
    assert.deepEqual(run({}, { [WORKFLOW]: GOOD_WORKFLOW, [ACTION]: GOOD_ACTION }, { rules: /./ }), { failures: [], review: [], status: 0 })
  })

  test('reports what the tools find under their own codes', () => {
    const result = run({}, { [WORKFLOW]: GOOD_WORKFLOW.replace(CHECKOUT, 'actions/checkout@v7'), [ACTION]: GOOD_ACTION }, { rules: /^[AZ]-/ })

    assert.deepEqual(result.failures.sort(), [`A-unpinned-uses ${WORKFLOW}:28`, `Z-unpinned-uses ${WORKFLOW}:28`])
    assert.equal(result.status, 1)
  })
})
