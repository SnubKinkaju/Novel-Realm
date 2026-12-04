#!/usr/bin/env node
/**
 * Runs a command that judges the whole client, and holds the unit of work only to what it added.
 *
 * The command runs in the folder this script is started from. When it fails, it runs again on the base of the unit, in
 * the same folder as it was then (lib/base.mjs): a line the base run printed too is not the unit's. The check fails for
 * the lines that are new, and passes with a note when there is none.
 *
 *   node tools/weaver/checks/whole-project.mjs -- node_modules/.bin/eslint . --max-warnings 0
 *
 * A check made of several runs of one command, and one that keeps files between its runs:
 *
 * - `--each app,test,node` runs the command once per value, all at the same time, with `{each}` standing for the value
 *   in its arguments; the check fails when one of the runs does.
 * - `{scratch}` in an argument is a folder this check keeps from one run to the next, and another one on the base.
 *
 *   node tools/weaver/checks/whole-project.mjs --each app,test,node -- node_modules/.bin/tsc -p tsconfig.{each}.json \
 *     --noEmit --incremental --tsBuildInfoFile {scratch}/{each}.tsbuildinfo --pretty false
 */
import { createHash } from 'node:crypto'
import { mkdirSync } from 'node:fs'
import { join, relative } from 'node:path'
import { onlyAdded } from '../lib/base.mjs'
import { run } from '../lib/run.mjs'
import { unitOfWork } from '../lib/unit.mjs'

const EACH = '{each}'
const SCRATCH = '{scratch}'

const separator = process.argv.indexOf('--')
const options = separator === -1 ? [] : process.argv.slice(2, separator)
const command = separator === -1 ? [] : process.argv.slice(separator + 1)
const each = options.length === 2 && options[0] === '--each'

if (command.length === 0 || (options.length > 0 && !each)) {
  console.error('usage: node tools/weaver/checks/whole-project.mjs [--each value,value...] -- <command> [arguments ...]')
  process.exit(2)
}

const unit = unitOfWork()
const values = each ? options[1].split(',') : [null]
// Weaver does not tell a check its name: the folder and the command stand for it wherever the check keeps something.
const name = createHash('sha256')
  .update(JSON.stringify([relative(unit.top, process.cwd()), ...process.argv.slice(2)]))
  .digest('hex')
  .slice(0, 16)

async function runAll(dir, base) {
  const scratch = join(unit.dir, 'whole-project', base ? `${name}-base` : name)

  if (command.some((argument) => argument.includes(SCRATCH))) mkdirSync(scratch, { recursive: true })

  const results = await Promise.all(
    values.map((value) => {
      const [program, ...args] = command.map((argument) =>
        (value === null ? argument : argument.replaceAll(EACH, value)).replaceAll(SCRATCH, scratch),
      )

      return run(unit, dir, program, args)
    }),
  )

  return { code: results.find((result) => result.code !== 0)?.code ?? 0, output: results.map((result) => result.output).join('\n') }
}

const verdict = await onlyAdded(unit, name, runAll)

console.log(verdict.output.trimEnd())
process.exitCode = verdict.pass ? 0 : 1
