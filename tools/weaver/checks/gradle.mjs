#!/usr/bin/env node
/**
 * Runs Gradle tasks of the project the check runs in, `apps/mobile` or `apps/api`, and holds the unit of work only to
 * the failures it added (lib/base.mjs runs the same tasks on the base when they fail).
 *
 *   node ../../tools/weaver/checks/gradle.mjs --rule mobile-compiles --missing mobile-toolchain-flagged --android \
 *     -- :app:compileDebugKotlin
 *
 * - `--rule <name>` names the rule a failure is reported under.
 * - `--missing <name>` names the rule that tells the owner the tasks did not run: a machine without the toolchain they
 *   need runs nothing, and the check passes with one finding under that rule.
 * - `--android` asks for the Android SDK as well as a JDK.
 */
import { spawnSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import { existsSync, readFileSync } from 'node:fs'
import { join, relative } from 'node:path'
import { onlyAdded } from '../lib/base.mjs'
import { run } from '../lib/run.mjs'
import { printFindings, unitOfWork } from '../lib/unit.mjs'

// --continue: a task that fails does not hide the next one, so one run reports every analysis (detekt of the sources,
// of the tests and of their fixtures).
const GRADLE_OPTIONS = ['--console=plain', '--warning-mode=none', '--continue']
// What Gradle says when the toolchain it found cannot build: the same failure on the base and the end would pass for
// nothing added, though nothing was built.
const UNUSABLE_TOOLCHAIN = /^.*(?:licen[cs]es (?:have|has) not been accepted|SDK location not found|No matching toolchains found|Could not determine java version).*$/m

function usage() {
  console.error('usage: node tools/weaver/checks/gradle.mjs --rule <name> --missing <name> [--android] -- <task> [task ...]')
  process.exit(2)
}

function parseArgs(argv) {
  const separator = argv.indexOf('--')
  const options = separator === -1 ? argv : argv.slice(0, separator)
  const tasks = separator === -1 ? [] : argv.slice(separator + 1)
  const valueOf = (flag) => (options.includes(flag) ? options[options.indexOf(flag) + 1] : undefined)
  const values = new Set(['--rule', '--missing'].map((flag) => options.indexOf(flag) + 1).filter((index) => index > 0))
  const known = options.every((option, index) => ['--rule', '--missing', '--android'].includes(option) || values.has(index))
  const rule = valueOf('--rule')
  const missing = valueOf('--missing')

  if (rule === undefined || missing === undefined || tasks.length === 0 || !known) usage()

  return { rule, missing, android: options.includes('--android'), tasks }
}

function hasJava() {
  const home = process.env.JAVA_HOME

  if (home !== undefined && existsSync(join(home, 'bin', 'java'))) return true

  return spawnSync('java', ['-version'], { stdio: 'ignore' }).status === 0
}

// The SDK Gradle finds: the variables of the environment, or the `sdk.dir` of the project's local.properties.
function hasAndroidSdk() {
  const fromEnvironment = [process.env.ANDROID_HOME, process.env.ANDROID_SDK_ROOT].filter((path) => path !== undefined)
  const properties = join(process.cwd(), 'local.properties')
  const fromProperties = existsSync(properties) ? /^sdk\.dir\s*=\s*(.+)$/m.exec(readFileSync(properties, 'utf8'))?.[1]?.trim() : undefined

  return [...fromEnvironment, fromProperties].some((path) => path !== undefined && existsSync(path))
}

function missingToolchain(android) {
  const missing = [...(hasJava() ? [] : ['a JDK (java on the PATH or JAVA_HOME)']), ...(android && !hasAndroidSdk() ? ['the Android SDK (ANDROID_HOME or sdk.dir in local.properties)'] : [])]

  return missing.length === 0 ? null : missing.join(' and ')
}

const args = parseArgs(process.argv.slice(2))
const unit = unitOfWork()
const project = relative(unit.top, process.cwd())
const missing = missingToolchain(args.android)

if (missing !== null) {
  printFindings([
    { rule: args.missing, file: project, message: `${args.tasks.join(' ')} did not run: this machine has no ${missing}, so nothing was checked` },
  ])
  process.exit(0)
}

// Weaver does not tell a check its name: the folder and the tasks stand for it where lib/base.mjs keeps the base run.
const name = createHash('sha256')
  .update(JSON.stringify(['gradle', project, ...args.tasks]))
  .digest('hex')
  .slice(0, 16)
// Through sh: a wrapper committed without its executable bit, as `apps/mobile/gradlew` is, runs all the same.
let endOutput = ''
const verdict = await onlyAdded(unit, name, async (dir, onBase) => {
  const result = await run(unit, dir, 'sh', ['gradlew', ...args.tasks, ...GRADLE_OPTIONS])

  if (!onBase) endOutput = result.output

  return result
})
const unusable = UNUSABLE_TOOLCHAIN.exec(endOutput)

if (unusable !== null) {
  console.error(endOutput.trimEnd())
  printFindings([{ rule: args.missing, file: project, message: `${args.tasks.join(' ')} did not build (${unusable[0].replace(/^[>\s]+/, '').replace(/\.\s*$/, '')}), so nothing was checked` }])
  process.exit(0)
}

console.error(verdict.output.trimEnd())
printFindings(verdict.pass ? [] : [{ rule: args.rule, file: project, message: verdict.output.trimEnd() }])
