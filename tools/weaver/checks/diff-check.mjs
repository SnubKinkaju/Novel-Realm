#!/usr/bin/env node
/**
 * Runs one of the project's diff checks on the unit of work Weaver judges, and hands its result back in Weaver's words.
 *
 * A diff check takes `--base <tree> --head <tree> --json` and prints `{ failures, review }` on its last line. This
 * script gives it the two trees of the unit, then prints `{ findings }`, each under the name its rule has in
 * `.weaver/project/checks.json` (lib/rule-names.mjs says how the entries before `--` name them):
 *
 *   node tools/weaver/checks/diff-check.mjs N1=kebab-case-file-names -- node scripts/check-naming.mjs
 *
 * The check runs in the folder this script is started from. The verdict is in the findings: this script fails only
 * when the check gave no result it could read.
 */
import { spawnSync } from 'node:child_process'
import { named, ruleNames } from '../lib/rule-names.mjs'
import { fromTop, printFindings, unitOfWork } from '../lib/unit.mjs'

const MAX_BUFFER = 256 * 1024 * 1024

function isFinding(value) {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof value.rule === 'string' &&
    typeof value.file === 'string' &&
    typeof value.message === 'string' &&
    (value.line === undefined || typeof value.line === 'number')
  )
}

function resultOf(stdout) {
  try {
    const { failures, review } = JSON.parse(stdout.trim().split('\n').at(-1) ?? '')

    return Array.isArray(failures) && Array.isArray(review) && [...failures, ...review].every(isFinding) ? { failures, review } : null
  } catch {
    return null
  }
}

const separator = process.argv.indexOf('--')
const [command, ...args] = separator === -1 ? [] : process.argv.slice(separator + 1)

if (command === undefined) {
  console.error('usage: node tools/weaver/checks/diff-check.mjs [CODE=name ...] -- <command> [arguments ...]')
  process.exit(2)
}

const names = ruleNames(process.argv.slice(2, separator))
const unit = unitOfWork()
const run = spawnSync(command, [...args, '--base', unit.base, '--head', unit.head, '--json'], {
  encoding: 'utf8',
  env: unit.env,
  maxBuffer: MAX_BUFFER,
})
const result = run.error === undefined ? resultOf(run.stdout) : null

if (result === null) {
  console.error(`${command} ${args.join(' ')} did not print its result as JSON:`)
  console.error(run.error?.message ?? `${run.stdout}${run.stderr}`)
  process.exit(1)
}

// What the check printed before its result is for whoever reads the run, not for Weaver.
process.stderr.write(`${run.stdout.trim().split('\n').slice(0, -1).join('\n')}\n${run.stderr}`.trimStart())
printFindings(
  [
    ...result.failures.map((finding) => named(finding, names.failures)),
    ...result.review.map((finding) => named(finding, names.review)),
  ].map((finding) => ({ ...finding, file: fromTop(unit, finding.file) })),
)
