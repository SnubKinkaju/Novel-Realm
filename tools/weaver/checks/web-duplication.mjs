#!/usr/bin/env node
/**
 * no-new-duplication: a unit of work adds no duplicated code to the web client. jscpd lists the clones of the web client
 * as the unit found it (lib/base.mjs), once per base tree, into a baseline kept in the folder of the unit; then it scans
 * the web client as it is now and fails for a clone the baseline does not have. A base older than the configuration of
 * jscpd is scanned with the configuration of the working tree, so that both scans count clones alike.
 *
 * Usage, from apps/web:
 *
 *   node ../../tools/weaver/checks/web-duplication.mjs
 */
import { copyFileSync, existsSync, mkdirSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { baseFolder } from '../lib/base.mjs'
import { run } from '../lib/run.mjs'
import { unitOfWork } from '../lib/unit.mjs'

const CONFIG = '.jscpd.json'

const unit = unitOfWork()
const baseline = join(unit.dir, 'jscpd', `${unit.base}.json`)
const jscpd = (dir, mode) => run(unit, dir, 'node_modules/.bin/jscpd', ['--config', CONFIG, '--baseline', baseline, mode])

async function verdict() {
  if (!existsSync(baseline)) {
    const base = baseFolder(unit)

    if (base === null) return { pass: false, output: 'the base of the unit has no web client to list the clones of' }

    mkdirSync(dirname(baseline), { recursive: true })

    if (!existsSync(join(base, CONFIG))) copyFileSync(CONFIG, join(base, CONFIG))

    const scan = await jscpd(base, '--update-baseline')

    if (scan.code !== 0) return { pass: false, output: `the base scan failed:\n${scan.output}` }
  }

  const scan = await jscpd(process.cwd(), '--fail-on-new-clones')

  return { pass: scan.code === 0, output: scan.output }
}

const { pass, output } = await verdict()

console.log(output.trimEnd())
process.exitCode = pass ? 0 : 1
