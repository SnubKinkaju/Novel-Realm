// Tests of the journeys, the summary and the verdict of app:bench (tools/tasks/_lib/bench.mjs), on results written here.
//
//   node --test tools/tasks/_test/bench.test.mjs        (mise tools:test runs it)
import assert from 'node:assert/strict'
import { mkdirSync, mkdtempSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { test } from 'node:test'
import { displayName, entries, journeyOf, latestBase, loadRun, offences, report } from '../_lib/bench.mjs'

const OPEN = 'navigation.NavigationBenchmark#openProfile'
const SCROLL = 'scroll.ScrollBenchmark#scrollLibrary'
const BUDGETS = {
  regression: { percent: 20, minimumMs: 2 },
  jank: { percent: 5, minFrames: 60 },
  journeys: {
    [OPEN]: { gfxFrameTime99thPercentileMs: 33 },
    'navigation.NavigationBenchmark#backFromNovel': { gfxFrameTime99thPercentileMs: 33 },
    [SCROLL]: { gfxFrameTime99thPercentileMs: 17 },
  },
}

const result = (medians, runs = 10) => ({ runs, medians })
const base = (journeys) => ({ device: 'Phone', journeys })

test('a journey of the JSON is named as the budgets name it, and shown as summary.txt shows it', () => {
  const journey = journeyOf({ className: 'com.novelrealm.baselineprofile.startup.StartupBenchmark', name: 'startCold[None]' })

  assert.equal(journey, 'startup.StartupBenchmark#startCold[None]')
  assert.equal(displayName(journey), 'StartupBenchmark.startCold[None]')
})

test('the journeys run one test class at a time, those of a rerun alone', () => {
  assert.deepEqual(entries(BUDGETS), [`${OPEN},navigation.NavigationBenchmark#backFromNovel`, SCROLL])
  assert.deepEqual(entries(BUDGETS, [SCROLL]), [SCROLL])
})

test('a median over its budget offends, and one at its budget does not', () => {
  assert.deepEqual(offences(BUDGETS, OPEN, result({ gfxFrameTime99thPercentileMs: 46 })), [
    'gfxFrameTime99thPercentileMs 46.0 over the budget of 33',
  ])
  assert.deepEqual(offences(BUDGETS, OPEN, result({ gfxFrameTime99thPercentileMs: 33 })), [])
})

test('the jank counts from 60 frames, and a missing result or metric offends', () => {
  const janky = { gfxFrameTime99thPercentileMs: 10, gfxFrameJankPercent: 8 }

  assert.deepEqual(offences(BUDGETS, OPEN, result({ ...janky, gfxFrameTotalCount: 59 })), [])
  assert.deepEqual(offences(BUDGETS, OPEN, result({ ...janky, gfxFrameTotalCount: 60 })), [
    'gfxFrameJankPercent 8.0 over the budget of 5',
  ])
  assert.deepEqual(offences(BUDGETS, OPEN, undefined), ['no result: the journey failed or did not run'])
  assert.deepEqual(offences(BUDGETS, OPEN, result({})), ['gfxFrameTime99thPercentileMs missing'])
})

test('a regression counts over 20 % and 2 ms, and the budgets drop out on an emulator', () => {
  const before = base({ [OPEN]: result({ gfxFrameTime99thPercentileMs: 8 }) })

  assert.deepEqual(offences(BUDGETS, OPEN, result({ gfxFrameTime99thPercentileMs: 10 }), before), [
    'gfxFrameTime99thPercentileMs 10.0, +25 % on 8.0',
  ])
  assert.deepEqual(offences(BUDGETS, OPEN, result({ gfxFrameTime99thPercentileMs: 9 }), before), [])
  assert.deepEqual(offences(BUDGETS, OPEN, result({ gfxFrameTime99thPercentileMs: 90 }), null, { limits: false }), [])
})

test('a journey fails only when its rerun offends too, whose results the report keeps', () => {
  const run = {
    [OPEN]: result({ gfxFrameTime99thPercentileMs: 46 }),
    'navigation.NavigationBenchmark#backFromNovel': result({ gfxFrameTime99thPercentileMs: 40 }),
    [SCROLL]: result({ gfxFrameTime99thPercentileMs: 12 }),
  }
  const rerun = {
    [OPEN]: result({ gfxFrameTime99thPercentileMs: 31 }),
    'navigation.NavigationBenchmark#backFromNovel': result({ gfxFrameTime99thPercentileMs: 41 }),
  }
  const { medians, text, failed } = report({ budgets: BUDGETS, run, rerun, base: null, label: 'v1.4.0', device: 'Phone' })

  assert.equal(failed, true)
  assert.equal(medians.journeys[OPEN].medians.gfxFrameTime99thPercentileMs, 31)
  assert.match(text, /passed on its rerun: NavigationBenchmark\.openProfile/)
  assert.match(text, /FAIL NavigationBenchmark\.backFromNovel: gfxFrameTime99thPercentileMs 41\.0 over the budget of 33/)
  assert.match(text, /NavigationBenchmark\.openProfile \(10 runs, no before\)/)
})

test('the results of a run folder are read from its JSON files, and the base is the latest run of the phone', () => {
  const dir = mkdtempSync(join(tmpdir(), 'bench-'))
  const write = (name, medians) => {
    mkdirSync(join(dir, name))
    writeFileSync(join(dir, name, 'medians.json'), JSON.stringify(medians))
  }

  write('v1.3.0', { device: 'Phone', measuredAt: '2026-12-01T10:00:00Z', journeys: {} })
  write('v1.4.0', { device: 'Phone', measuredAt: '2026-12-05T10:00:00Z', journeys: {} })
  write('emulator-v1.4.0', { device: 'Emulator', measuredAt: '2026-12-06T10:00:00Z', journeys: {} })
  writeFileSync(
    join(dir, 'v1.4.0', 'ScrollBenchmark.json'),
    JSON.stringify({
      benchmarks: [
        {
          className: 'com.novelrealm.baselineprofile.scroll.ScrollBenchmark',
          name: 'scrollLibrary',
          metrics: { gfxFrameTime99thPercentileMs: { median: 12, runs: [11, 12, 13] } },
        },
      ],
    }),
  )

  assert.deepEqual(loadRun(join(dir, 'v1.4.0')), { [SCROLL]: result({ gfxFrameTime99thPercentileMs: 12 }, 3) })
  assert.equal(latestBase(dir, 'Phone', 'v1.5.0'), join(dir, 'v1.4.0'))
  assert.equal(latestBase(dir, 'Phone', 'v1.4.0'), join(dir, 'v1.3.0'))
  assert.equal(latestBase(dir, 'Tablet', 'v1.5.0'), null)
})
