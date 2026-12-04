#!/usr/bin/env node
/**
 * Lists for the owner the breaking changes the unit of work made to the API contract: oasdiff compares the OpenAPI
 * description of the unit's base with that of its end, and each change of level ERR (a path, an operation, a parameter,
 * a response property or an enum value removed or added where clients cannot take it, a request field made required)
 * becomes one finding. Installed apps cannot be forced to update, so the owner decides whether the change ships; the
 * rule is of level human, it holds nothing.
 *
 *   node tools/weaver/checks/openapi-breaking.mjs --rule api-breaking-changes-flagged --missing api-breaking-tool-flagged \
 *     --spec apps/api/openapi.json
 *
 * - `--rule <name>` names the rule each breaking change is listed under.
 * - `--missing <name>` names the rule that tells the owner the contract was not compared: oasdiff is not installed.
 * - `--spec <path>` is the description, from the repository root.
 *
 * A unit that creates or deletes the description compares nothing.
 */
import { spawnSync } from 'node:child_process'
import { mkdtempSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { printFindings, showAt, unitOfWork } from '../lib/unit.mjs'

const BREAKING = 3

function usage() {
  console.error('usage: node tools/weaver/checks/openapi-breaking.mjs --rule <name> --missing <name> --spec <path>')
  process.exit(2)
}

function parseArgs(argv) {
  const valueOf = (flag) => (argv.includes(flag) ? argv[argv.indexOf(flag) + 1] : undefined)
  const args = { rule: valueOf('--rule'), missing: valueOf('--missing'), spec: valueOf('--spec') }

  if (Object.values(args).some((value) => value === undefined) || argv.length !== 6) usage()

  return args
}

// mise puts oasdiff on the PATH of its tasks and of an activated shell; a hook may run without either.
function oasdiffCommand() {
  if (spawnSync('oasdiff', ['--version'], { stdio: 'ignore' }).status === 0) return ['oasdiff']

  const located = spawnSync('mise', ['which', 'oasdiff'], { encoding: 'utf8' })

  return located.status === 0 ? [located.stdout.trim()] : null
}

const args = parseArgs(process.argv.slice(2))
const unit = unitOfWork()
const before = showAt(unit, unit.base, args.spec)
const after = showAt(unit, unit.head, args.spec)

if (before === null || after === null) {
  printFindings([])
  process.exit(0)
}

const oasdiff = oasdiffCommand()

if (oasdiff === null) {
  printFindings([{ rule: args.missing, file: args.spec, message: 'oasdiff is not installed (mise install installs it): the contract was not compared' }])
  process.exit(0)
}

const dir = mkdtempSync(join(unit.dir, 'openapi-breaking-'))
writeFileSync(join(dir, 'base.json'), before)
writeFileSync(join(dir, 'head.json'), after)

const result = spawnSync(oasdiff[0], ['breaking', join(dir, 'base.json'), join(dir, 'head.json'), '--format', 'json'], {
  encoding: 'utf8',
  maxBuffer: 64 * 1024 * 1024,
})

if (result.status !== 0) {
  console.error(result.stderr.trimEnd())
  process.exit(2)
}

const changes = JSON.parse(result.stdout || '[]').filter((change) => change.level >= BREAKING)

printFindings(
  changes.map((change) => ({
    rule: args.rule,
    file: args.spec,
    message: `${change.operation} ${change.path} (${change.operationId ?? 'no operationId'}): ${change.text} [${change.id}]`,
  })),
)
