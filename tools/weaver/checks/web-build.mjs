#!/usr/bin/env node
/**
 * Builds the web client into the folder of the unit of work, then runs its check of a build,
 * `scripts/check-bundle-budget.mjs`. A failure the budget explains is compared with the same build on the base of the
 * unit (lib/base.mjs):
 *
 * - `bundle-within-budget`: the unit crossed a bundle budget;
 * - `bundle-growth-flagged`: a budget was crossed before the unit, which grew it further; for the owner;
 * - `web-builds`: the build failed, or the budget check did without saying which budget is crossed.
 *
 * Usage, from apps/web:
 *
 *   node ../../tools/weaver/checks/web-build.mjs
 */
import { join } from 'node:path'
import { onBase } from '../lib/base.mjs'
import { compareBuild, isExplained } from '../lib/build-failures.mjs'
import { run } from '../lib/run.mjs'
import { fromTop, printFindings, unitOfWork } from '../lib/unit.mjs'

// Each kind of failure with its rule and the file that states what the rule holds the web client to.
const PLACES = {
  budget: ['bundle-within-budget', 'bundle-budget.json'],
  build: ['web-builds', 'vite.config.ts'],
}

const unit = unitOfWork()

async function build(dir, dist) {
  const steps = [
    ['node_modules/.bin/vite', ['build', '--outDir', dist, '--emptyOutDir', '--logLevel', 'warn']],
    [process.execPath, ['scripts/check-bundle-budget.mjs', dist]],
  ]
  const outputs = []

  for (const [command, args] of steps) {
    const step = await run(unit, dir, command, args)

    outputs.push(step.output)
    if (step.code !== 0) return { code: step.code, output: outputs.join('\n') }
  }

  return { code: 0, output: outputs.join('\n') }
}

async function findings() {
  const end = await build(process.cwd(), join(unit.dir, 'dist'))

  process.stderr.write(end.output)

  if (end.code === 0) return []

  const base = isExplained(end.output) ? await onBase(unit, 'build', (dir) => build(dir, join(unit.dir, 'dist-base'))) : null
  const { failures, notes } = compareBuild(end.output, base === null || base.code === 0 ? '' : base.output)
  const finding = (kind, message) => ({ rule: PLACES[kind][0], file: fromTop(unit, PLACES[kind][1]), message })

  return [
    ...failures.map(({ kind, message }) => finding(kind, message)),
    ...notes.map((message) => ({ ...finding('budget', message), rule: 'bundle-growth-flagged' })),
  ]
}

printFindings(await findings())
