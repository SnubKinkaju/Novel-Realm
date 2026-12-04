import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { chmodSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'

const HERE = dirname(fileURLToPath(import.meta.url))
const IDENTITY = ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false']
const STRICT = ['#!/usr/bin/env bash', '# Says hello.', 'set -euo pipefail', '']

function write(top, files) {
  for (const [path, text] of Object.entries(files)) {
    mkdirSync(dirname(join(top, path)), { recursive: true })
    writeFileSync(join(top, path), text)
    if (text.startsWith('#!')) chmodSync(join(top, path), 0o755)
  }
}

/** The layout rules only: ShellCheck and shfmt are judged by their own tests, and may be missing here. */
function check(base, head) {
  const top = mkdtempSync(join(tmpdir(), 'shell-check-'))
  const git = (args) => execFileSync('git', ['-C', top, ...IDENTITY, ...args], { encoding: 'utf8' })

  try {
    git(['init', '-q'])
    write(top, base)
    git(['add', '-A'])
    git(['commit', '-q', '--allow-empty', '-m', 'base'])
    write(top, head)
    git(['add', '-A'])

    let stdout

    try {
      stdout = execFileSync(process.execPath, [join(HERE, '..', 'check-shell.mjs'), '--base', 'HEAD', '--json'], { cwd: top, encoding: 'utf8' })
    } catch (error) {
      stdout = error.stdout
    }

    const result = JSON.parse(stdout.trim().split('\n').at(-1))
    const layout = (list) => list.filter(({ rule }) => /^S\d/.test(rule)).map(({ rule, file, line }) => `${rule} ${file}:${line}`)

    return { failures: layout(result.failures), review: layout(result.review) }
  } finally {
    rmSync(top, { recursive: true, force: true })
  }
}

describe('check-shell', () => {
  test('passes an airy script with a header, strict mode and main', () => {
    const script = [...STRICT, 'greet() {', '  local name=$1', '', '  echo "Hello, $name."', '}', '', 'main() {', '  greet "$@"', '}', '', 'main "$@"', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/hello': script }), { failures: [], review: [] })
  })

  test('fails two commands on one line, but not `; then`, `; do` or a C-style for', () => {
    const script = [...STRICT, 'if true; then', '  echo a; echo b', 'fi', '', 'for ((i = 0; i < 2; i++)); do', '  echo "$i"', 'done', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/run.sh': script }).failures, ['S5 tools/run.sh:6'])
  })

  test('fails a block followed by a command without a blank line', () => {
    const script = [...STRICT, 'if true; then', '  echo a', 'fi', 'echo b', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/run.sh': script }).failures, ['S4 tools/run.sh:8'])
  })

  test('reads no semicolon inside strings, comments and here-documents', () => {
    const script = [...STRICT, "echo 'a; b'", 'echo "c; d" # e; f', 'cat <<EOF', 'g; h', 'EOF', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/run.sh': script }).failures, [])
  })

  test('asks a new script with functions for main, and only lists it on a modified one', () => {
    const old = [...STRICT, 'greet() {', '  echo hi', '}', '', 'greet', ''].join('\n')
    const changed = old.replace('echo hi', 'echo hello')

    assert.deepEqual(check({}, { 'tools/new': old }).failures, ['S2 tools/new:5'])
    assert.deepEqual(check({ 'tools/old': old }, { 'tools/old': changed }), { failures: [], review: ['S2 tools/old:5'] })
  })

  test('accepts set -uo pipefail only with a comment saying why', () => {
    const silent = ['#!/usr/bin/env bash', '# Runs.', 'set -uo pipefail', ''].join('\n')
    const said = ['#!/usr/bin/env bash', '# Runs.', 'set -uo pipefail # every scenario runs, the failures are counted', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/a': silent }).failures, ['S7 tools/a:3'])
    assert.deepEqual(check({}, { 'tools/b': said }).failures, [])
  })

  test('fails a function longer than 40 lines, a banner and an unreadonly UPPER_CASE global', () => {
    const body = Array.from({ length: 40 }, (_, index) => `  echo ${index}${index % 10 === 9 ? '\n' : ''}`)
    const script = [...STRICT, '# ------ steps', 'MODE=fast', '', 'long() {', ...body, '}', '', 'main() {', '  long', '}', '', 'main "$@"', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/run': script }).failures.sort(), ['S3 tools/run:8', 'S8 tools/run:5', 'S9 tools/run:6'])
  })

  test('lists for review a variable a function sets without local', () => {
    const script = [...STRICT, 'count=0', '', 'bump() {', '  count=$((count + 1))', '}', '', 'main() {', '  bump', '}', '', 'main "$@"', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/run': script }).review, ['S10 tools/run:8'])
  })

  test('fails a script that reads a lowercase variable it never sets, such as one a sourced library sets', () => {
    const library = ['# What the tasks share. Sourced, never run.', '# shellcheck shell=bash', '', 'root=/srv', ''].join('\n')
    const task = [...STRICT, 'source tools/_lib/common.sh', '', 'echo "$root" "${root}/docs"', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/_lib/common.sh': library, 'tools/run': task }).failures, ['S12 tools/run:7'])
  })

  test('accepts the constants of a library, its own variables, the flags of mise and the variables of a bats run', () => {
    const library = ['# What the tasks share. Sourced, never run.', '# shellcheck shell=bash', '', 'readonly ROOT=/srv', ''].join('\n')
    const task = [
      ...STRICT,
      'source tools/_lib/common.sh',
      '',
      'main() {',
      '  local api=${usage_api:-http://localhost}',
      '  local -a names=()',
      '',
      '  read -r first _ <<< "$api"',
      '  mapfile -t names < "$ROOT/names"',
      "  echo \"$first ${names[0]} ${#names[@]}\" '$quoted' # $commented",
      '}',
      '',
      'main "$@"',
      '',
    ].join('\n')
    const tests = ['#!/usr/bin/env bats', '# Tests of the run.', '', '@test "runs" {', '  run tools/run', '  echo "$status $output"', '}', ''].join('\n')

    assert.deepEqual(check({}, { 'tools/_lib/common.sh': library, 'tools/run': task, 'tools/_test/run.bats': tests }).failures, [])
  })

  test('leaves gradlew, files with another extension and libraries without a shebang to their own rules', () => {
    const library = ['# What the tasks share. Sourced, never run.', '# shellcheck shell=bash', '', 'shared() {', '  echo shared', '}', ''].join('\n')

    assert.deepEqual(check({}, { 'apps/api/gradlew': '#!/bin/sh\na;b\n', 'tools/a.py': 'a; b\n', 'tools/_lib/common.sh': library }), {
      failures: [],
      review: [],
    })
  })

  test('asks a bats file for neither strict mode nor main, which bats provides', () => {
    const tests = [
      '#!/usr/bin/env bats',
      '# Tests of the greeting.',
      '',
      'greet() {',
      '  echo hello',
      '}',
      '',
      '@test "greets" {',
      '  run -0 greet',
      '}',
      '',
    ].join('\n')

    assert.deepEqual(check({}, { 'tools/_test/greet.bats': tests }).failures, [])
  })
})
