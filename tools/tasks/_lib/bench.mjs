/**
 * The journeys, the summary and the verdict of `mise app:bench`, from the Macrobenchmark results it pulls from the
 * phone and the budgets of apps/mobile/baselineprofile/budgets.json.
 *
 *   node tools/tasks/_lib/bench.mjs entries <budgets> [journey...]
 *   node tools/tasks/_lib/bench.mjs offenders --budgets <file> --run <folder> [--base <folder>] [--regressions-only]
 *   node tools/tasks/_lib/bench.mjs report --budgets <file> --run <folder> [--rerun <folder>] [--base <folder>]
 *       --label <label> --device <device> [--regressions-only]
 *   node tools/tasks/_lib/bench.mjs base --dir <folder> --device <device> --exclude <label>
 *
 * entries prints the `am instrument -e class` argument of each test class, its journeys joined by commas, those named
 * only when some are. offenders prints the journeys over their budget or regressed, one per line. report writes the
 * summary.txt and the medians.json of the run folder, prints the summary and fails when a journey offends in the run
 * and again in its rerun: never on one run alone. base prints the latest earlier run of the same device.
 * --regressions-only leaves the budgets out, which are the phone's: an emulator is compared with its own runs only.
 */
import { existsSync, readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { parseArgs } from 'node:util'
import { pathToFileURL } from 'node:url'

/** The package of the journeys, which the budgets and am instrument leave out. */
export const TESTS = 'com.novelrealm.baselineprofile'

const FIRST = ['timeToInitialDisplayMs', 'timeToFullDisplayMs', 'gfxFrameTotalCount', 'gfxFrameJankPercent']
const FRAMES = 'gfxFrameTotalCount'
const JANK = 'gfxFrameJankPercent'

/** A journey as the budgets name it, `reading.ReaderScreenJourneys#openReaderAtTop`, from a result of the JSON. */
export function journeyOf(benchmark) {
  return `${benchmark.className.replace(`${TESTS}.`, '')}#${benchmark.name}`
}

/** The journey as summary.txt shows it: `ReaderScreenJourneys.openReaderAtTop`. */
export function displayName(journey) {
  const [className, method] = journey.split('#')

  return `${className.split('.').pop()}.${method}`
}

/** The `-e class` arguments that run [journeys] (all of the budgets when none), one per test class. */
export function entries(budgets, journeys = []) {
  const wanted = journeys.length > 0 ? journeys : Object.keys(budgets.journeys)
  const byClass = new Map()

  for (const journey of wanted) {
    const className = journey.split('#')[0]

    byClass.set(className, [...(byClass.get(className) ?? []), journey])
  }

  return [...byClass.values()].map((listed) => listed.join(','))
}

/** The results of every JSON of [folder], by journey: the medians and the number of iterations. */
export function loadRun(folder) {
  const found = {}

  if (!existsSync(folder)) return found

  for (const file of readdirSync(folder).filter((name) => name.endsWith('.json') && name !== 'medians.json')) {
    let data

    try {
      data = JSON.parse(readFileSync(join(folder, file), 'utf8'))
    } catch {
      continue
    }

    for (const benchmark of data.benchmarks ?? []) found[journeyOf(benchmark)] = resultOf(benchmark)
  }

  return found
}

function resultOf(benchmark) {
  const metrics = Object.entries(benchmark.metrics ?? {})
  const medians = Object.fromEntries(metrics.map(([name, metric]) => [name, metric.median]))

  for (const [name, metric] of Object.entries(benchmark.sampledMetrics ?? {})) {
    for (const percentile of ['P50', 'P90', 'P95', 'P99']) medians[`${name} ${percentile}`] = metric[percentile]
  }

  return { runs: metrics[0]?.[1].runs?.length ?? 0, medians }
}

/** The medians.json of an earlier run, or nothing. */
export function loadBase(folder) {
  if (!folder || !existsSync(join(folder, 'medians.json'))) return null

  return JSON.parse(readFileSync(join(folder, 'medians.json'), 'utf8'))
}

/**
 * What [journey] offends in [result], each a sentence: a budget exceeded, unless [limits] is false, a frame count
 * without the jank allowed, a metric worse than in [base] by more than the regression the budgets allow. A journey
 * without results offends, and one without a metric its budget names.
 */
export function offences(budgets, journey, result, base, { limits: applied = true } = {}) {
  if (!result) return ['no result: the journey failed or did not run']

  const found = []
  const limits = { ...budgets.journeys[journey] }
  const { jank, regression } = budgets
  const frames = result.medians[FRAMES]

  if (jank && frames >= jank.minFrames) limits[JANK] = Math.min(limits[JANK] ?? Infinity, jank.percent)

  for (const [metric, limit] of Object.entries(limits)) {
    const value = result.medians[metric]

    if (value === undefined) {
      found.push(`${metric} missing`)
      continue
    }

    if (applied && value > limit) found.push(`${metric} ${value.toFixed(1)} over the budget of ${limit}`)

    const before = base?.journeys?.[journey]?.medians?.[metric]

    if (before > 0 && regressed(value, before, metric, regression)) {
      found.push(`${metric} ${value.toFixed(1)}, ${percentChange(value, before)} on ${before.toFixed(1)}`)
    }
  }

  return found
}

function regressed(value, before, metric, regression) {
  if (!regression) return false

  const floor = metric.endsWith('Ms') ? (regression.minimumMs ?? 0) : 0

  return value > before * (1 + regression.percent / 100) && value - before >= floor
}

function percentChange(value, before) {
  const change = ((value - before) / before) * 100

  return `${change >= 0 ? '+' : ''}${change.toFixed(0)} %`
}

/** The journeys of the budgets that offend in [run], against [base]. */
export function offenders(budgets, run, base, options = {}) {
  return Object.keys(budgets.journeys).filter(
    (journey) => offences(budgets, journey, run[journey], base, options).length > 0,
  )
}

/**
 * The final results, the verdict and the text of summary.txt: a journey that offended in [run] fails when it offends
 * in [rerun] too, its rerun's results kept; one that passed its rerun is listed as passed on a rerun.
 */
export function report({ budgets, run, rerun = {}, base, label, device, limits = true }) {
  const results = { ...run }
  const failures = []
  const recovered = []

  for (const journey of offenders(budgets, run, base, { limits })) {
    const again = rerun[journey]
    const kept = again ?? run[journey]
    const found = offences(budgets, journey, kept, base, { limits })

    if (again) results[journey] = again
    if (found.length > 0) failures.push([journey, found])
    else recovered.push(journey)
  }

  const medians = { label, device, journeys: results }
  const text = [summaryText(results, base), verdictText(failures, recovered, budgets)].join('\n')

  return { medians, text, failed: failures.length > 0 }
}

function summaryText(results, base) {
  const lines = []

  for (const journey of Object.keys(results).sort(byDisplayName)) {
    const now = results[journey]
    const then = base?.journeys?.[journey]
    const origin = then ? `, before ${then.runs} runs` : ', no before'

    lines.push('', `${displayName(journey)} (${now.runs} runs${origin})`)
    lines.push(`  ${'metric'.padEnd(40)} ${'before'.padStart(9)} ${'after'.padStart(9)} ${'change'.padStart(8)}`)

    for (const metric of Object.keys(now.medians).sort(byImportance)) {
      const value = now.medians[metric]
      const old = then?.medians?.[metric]
      const change = old ? percentChange(value, old) : ''
      const oldText = old === undefined ? '-' : old.toFixed(1)

      lines.push(`  ${metric.padEnd(40)} ${oldText.padStart(9)} ${value.toFixed(1).padStart(9)} ${change.padStart(8)}`)
    }
  }

  return lines.join('\n')
}

function byDisplayName(left, right) {
  return displayName(left).localeCompare(displayName(right))
}

function byImportance(left, right) {
  const rank = (metric) => (FIRST.includes(metric) ? FIRST.indexOf(metric) : FIRST.length)

  return rank(left) - rank(right) || left.localeCompare(right)
}

function verdictText(failures, recovered, budgets) {
  const lines = ['', `Budgets: ${Object.keys(budgets.journeys).length} journeys`]

  for (const [journey, found] of failures) lines.push(`  FAIL ${displayName(journey)}: ${found.join('; ')}`)
  for (const journey of recovered) lines.push(`  passed on its rerun: ${displayName(journey)}`)

  lines.push(failures.length > 0 ? `${failures.length} journeys fail.` : 'Every journey holds.')

  return `${lines.join('\n')}\n`
}

/** The latest folder of [dir] measured on [device], other than [exclude]: the run to compare with. */
export function latestBase(dir, device, exclude) {
  if (!existsSync(dir)) return null

  const runs = readdirSync(dir)
    .filter((name) => name !== exclude)
    .map((name) => ({ folder: join(dir, name), medians: loadBase(join(dir, name)) }))
    .filter(({ medians }) => medians?.device === device)
    .sort((left, right) => (left.medians.measuredAt ?? '').localeCompare(right.medians.measuredAt ?? ''))

  return runs.at(-1)?.folder ?? null
}

function main() {
  const { values, positionals } = parseArgs({
    allowPositionals: true,
    options: {
      budgets: { type: 'string' },
      run: { type: 'string' },
      rerun: { type: 'string' },
      base: { type: 'string' },
      label: { type: 'string' },
      device: { type: 'string' },
      dir: { type: 'string' },
      exclude: { type: 'string' },
      'regressions-only': { type: 'boolean', default: false },
    },
  })
  const [command, ...rest] = positionals
  const readBudgets = (file) => JSON.parse(readFileSync(file, 'utf8'))

  switch (command) {
    case 'entries':
      console.log(entries(readBudgets(rest[0]), rest.slice(1)).join('\n'))
      break
    case 'offenders':
      console.log(
        offenders(readBudgets(values.budgets), loadRun(values.run), loadBase(values.base), {
          limits: !values['regressions-only'],
        }).join('\n'),
      )
      break
    case 'report':
      writeReport(values, readBudgets(values.budgets))
      break
    case 'base':
      console.log(latestBase(values.dir, values.device, values.exclude) ?? '')
      break
    default:
      throw new Error(`unknown command "${command}": entries, offenders, report or base`)
  }
}

function writeReport(values, budgets) {
  const { medians, text, failed } = report({
    budgets,
    run: loadRun(values.run),
    rerun: values.rerun ? loadRun(values.rerun) : {},
    base: loadBase(values.base),
    label: values.label,
    device: values.device,
    limits: !values['regressions-only'],
  })

  medians.measuredAt = new Date().toISOString()
  writeFileSync(join(values.run, 'medians.json'), `${JSON.stringify(medians, null, 2)}\n`)
  writeFileSync(join(values.run, 'summary.txt'), text)
  console.log(text)
  process.exitCode = failed ? 1 : 0
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) main()
