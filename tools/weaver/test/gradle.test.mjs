import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { chmodSync, mkdirSync, mkdtempSync, rmSync, symlinkSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { runCheck, unitFixture } from './fixtures.mjs'

const GRADLE = fileURLToPath(new URL('../checks/gradle.mjs', import.meta.url))
// The programs the check and the fake gradlew use, and no JDK, whatever this machine has installed.
const TOOLS = mkdtempSync(join(tmpdir(), 'gradle-tools-'))

for (const program of ['git', 'tar', 'sh', 'grep']) {
  symlinkSync(execFileSync('sh', ['-c', `command -v ${program}`], { encoding: 'utf8' }).trim(), join(TOOLS, program))
}

const NODE_ONLY = `${TOOLS}:${dirname(process.execPath)}`

// A gradlew, committed without its executable bit as apps/mobile/gradlew is, that fails with one line per `FAIL` line of Src.kt, as a compiler names an error, and passes without any.
const GRADLEW = [
  '#!/bin/sh',
  'grep -n FAIL app/Src.kt | while IFS=: read -r line _; do echo "e: file://$PWD/app/Src.kt:$line:1 Unresolved reference"; done',
  'echo "BUILD FAILED in 1s"',
  'grep -q FAIL app/Src.kt && exit 1',
  'exit 0',
  '',
].join('\n')

/** A folder holding an executable `java`, standing for a JDK. */
function fakeJava() {
  const bin = mkdtempSync(join(tmpdir(), 'fake-java-'))

  writeFileSync(join(bin, 'java'), '#!/bin/sh\nexit 0\n')
  chmodSync(join(bin, 'java'), 0o755)

  return bin
}

function gradle(base, head, { path, args = ['--rule', 'mobile-compiles', '--missing', 'mobile-toolchain-flagged', '--', ':app:compileDebugKotlin'], sdk = false } = {}) {
  const fixture = unitFixture({ 'apps/mobile/gradlew': GRADLEW, ...base }, head)

  try {
    if (sdk) {
      mkdirSync(join(fixture.top, 'sdk'))
      writeFileSync(join(fixture.top, 'apps/mobile/local.properties'), `sdk.dir=${join(fixture.top, 'sdk')}\n`)
    }

    // The SDK of this machine stays out, as the JDK does: a CI runner sets ANDROID_HOME.
    const { ANDROID_HOME: _home, ANDROID_SDK_ROOT: _root, ...inherited } = fixture.env
    const env = { ...inherited, PATH: path, JAVA_HOME: '' }

    return runCheck({ ...fixture, env }, GRADLE, args, join(fixture.top, 'apps/mobile'))
  } finally {
    fixture.remove()
  }
}

describe('gradle', { after: () => rmSync(TOOLS, { recursive: true, force: true }) }, () => {
  test('runs nothing without a JDK, and tells the owner that nothing was checked', () => {
    const run = gradle({ 'apps/mobile/app/Src.kt': 'ok\n' }, { 'apps/mobile/app/Src.kt': 'FAIL\n' }, { path: NODE_ONLY })

    assert.equal(run.code, 0)
    assert.deepEqual(
      run.findings.map(({ rule, file }) => `${rule} ${file}`),
      ['mobile-toolchain-flagged apps/mobile'],
    )
    assert.match(run.findings[0].message, /no a JDK/)
  })

  test('asks for the Android SDK too with --android, and finds it in local.properties', () => {
    const java = fakeJava()

    try {
      const path = `${java}:${NODE_ONLY}`
      const args = ['--rule', 'mobile-compiles', '--missing', 'mobile-toolchain-flagged', '--android', '--', ':app:compileDebugKotlin']
      const without = gradle({ 'apps/mobile/app/Src.kt': 'ok\n' }, { 'apps/mobile/app/Src.kt': 'ok\n' }, { path, args })
      const withSdk = gradle({ 'apps/mobile/app/Src.kt': 'ok\n' }, { 'apps/mobile/app/Src.kt': 'ok\n' }, { path, args, sdk: true })

      assert.match(without.findings[0].message, /the Android SDK/)
      assert.deepEqual(withSdk.findings, [])
    } finally {
      rmSync(java, { recursive: true, force: true })
    }
  })

  test('fails for the errors the unit added, and not for the ones its base already had, wherever they moved', () => {
    const java = fakeJava()

    try {
      const path = `${java}:${NODE_ONLY}`
      const added = gradle({ 'apps/mobile/app/Src.kt': 'ok\n' }, { 'apps/mobile/app/Src.kt': 'ok\nFAIL\n' }, { path })
      const older = gradle({ 'apps/mobile/app/Src.kt': 'FAIL\n' }, { 'apps/mobile/app/Src.kt': 'new line\nFAIL\n' }, { path })

      assert.equal(added.code, 0, added.stdout)
      assert.deepEqual(
        added.findings.map(({ rule, file }) => `${rule} ${file}`),
        ['mobile-compiles apps/mobile'],
      )
      assert.match(added.findings[0].message, /Src\.kt:2:1 Unresolved reference/)
      assert.deepEqual(older.findings, [])
    } finally {
      rmSync(java, { recursive: true, force: true })
    }
  })

  test('tells the owner that nothing was checked when the toolchain it found cannot build, before and after the unit alike', () => {
    const java = fakeJava()
    const licences = '#!/bin/sh\necho "> Failed to install the following Android SDK packages as some licences have not been accepted."\nexit 1\n'

    try {
      const run = gradle({ 'apps/mobile/gradlew': licences, 'apps/mobile/app/Src.kt': 'ok\n' }, { 'apps/mobile/app/Src.kt': 'ok\nok\n' }, { path: `${java}:${NODE_ONLY}` })

      assert.equal(run.code, 0)
      assert.deepEqual(
        run.findings.map(({ rule, file }) => `${rule} ${file}`),
        ['mobile-toolchain-flagged apps/mobile'],
      )
      assert.match(run.findings[0].message, /licences have not been accepted/)
    } finally {
      rmSync(java, { recursive: true, force: true })
    }
  })

  test('gives each project its own base, when two projects of one unit fail as they did before', () => {
    const java = fakeJava()
    const failing = { 'apps/mobile/gradlew': GRADLEW, 'apps/mobile/app/Src.kt': 'FAIL\n', 'apps/api/gradlew': GRADLEW, 'apps/api/app/Src.kt': 'FAIL\n' }
    const fixture = unitFixture(failing, { 'apps/mobile/app/Src.kt': 'line\nFAIL\n', 'apps/api/app/Src.kt': 'line\nFAIL\n' })

    try {
      const env = { ...fixture.env, PATH: `${java}:${NODE_ONLY}`, JAVA_HOME: '' }
      const args = ['--rule', 'compiles', '--missing', 'toolchain-flagged', '--', 'build']
      const runs = ['apps/mobile', 'apps/api'].map((project) => runCheck({ ...fixture, env }, GRADLE, args, join(fixture.top, project)))

      assert.deepEqual(
        runs.map((run) => run.findings),
        [[], []],
      )
    } finally {
      fixture.remove()
      rmSync(java, { recursive: true, force: true })
    }
  })

  test('refuses to run without its rules or a task', () => {
    const run = gradle({}, {}, { path: NODE_ONLY, args: ['--rule', 'a', '--', 'build'] })

    assert.equal(run.code, 2)
  })
})
