#!/usr/bin/env node
/**
 * Bundle budget gate. Three numbers, measured gzipped:
 *
 * - INITIAL: the entry chunk and every `index.html` modulepreload, what the browser loads before anything renders. A
 *   page chunk landing back in it (a static import where a lazy one was meant) shows up here and nowhere else.
 * - LARGEST: a chunk that dwarfs the rest is a chunk that should be split.
 * - TOTAL: a ceiling on adding dependencies. Splitting pushes it slightly up while pushing INITIAL sharply down, so it
 *   is never read on its own.
 *
 * The budget is a ratchet, not a target: a change that shrinks the bundle lowers the numbers in the same commit, or the
 * gain is silently given back.
 *
 * Usage: node scripts/check-bundle-budget.mjs [distDir]
 */
import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { gzipSync } from 'node:zlib'

const root = dirname(dirname(fileURLToPath(import.meta.url)))
const distDir = process.argv[2] ?? join(root, 'dist')
const budget = JSON.parse(readFileSync(join(root, 'bundle-budget.json'), 'utf8'))

// The level the budget is written at, and the one to give nginx's `gzip_comp_level` once it compresses: a budget
// measuring a payload nobody serves quietly passes.
const GZIP_LEVEL = 6
const LISTED_CHUNKS = 8

/** Gzipped size in kB, one decimal: the unit the budget is written in. */
function gzipKb(path) {
  return Number((gzipSync(readFileSync(path), { level: GZIP_LEVEL }).length / 1024).toFixed(1))
}

/** The scripts index.html loads or preloads: what the app needs before anything renders. */
function initialChunkNames() {
  const html = readFileSync(join(distDir, 'index.html'), 'utf8')

  return new Set([...html.matchAll(/(?:src|href)="\/assets\/([^"]+\.js)"/g)].map((match) => match[1]))
}

const sum = (chunks) => Number(chunks.reduce((total, chunk) => total + chunk.kb, 0).toFixed(1))

if (!existsSync(distDir)) {
  console.error(`bundle-budget: no build found at ${distDir}; run \`vite build\` first.`)
  process.exit(1)
}

const chunks = readdirSync(join(distDir, 'assets'))
  .filter((name) => name.endsWith('.js'))
  .map((name) => ({ name, kb: gzipKb(join(distDir, 'assets', name)) }))
  .sort((left, right) => right.kb - left.kb)

const totalKb = sum(chunks)
const [largest] = chunks
const initial = initialChunkNames()
const initialChunks = chunks.filter((chunk) => initial.has(chunk.name))
const initialKb = sum(initialChunks)
const failures = []

if (initialKb > budget.initialJsGzipKb) {
  failures.push(
    `initial payload is ${String(initialKb)} kB gzip over ${String(initialChunks.length)} chunks, budget is ${String(budget.initialJsGzipKb)} kB`,
  )
}

if (largest !== undefined && largest.kb > budget.largestChunkGzipKb) {
  failures.push(`largest chunk ${largest.name} is ${String(largest.kb)} kB gzip, budget is ${String(budget.largestChunkGzipKb)} kB`)
}

if (totalKb > budget.totalJsGzipKb) {
  failures.push(`total JavaScript is ${String(totalKb)} kB gzip, budget is ${String(budget.totalJsGzipKb)} kB`)
}

console.log(`bundle-budget: ${String(chunks.length)} chunks, ${String(initialKb)} kB gzip initial, ${String(totalKb)} kB gzip total`)
for (const chunk of chunks.slice(0, LISTED_CHUNKS)) console.log(`  ${chunk.kb.toFixed(1).padStart(7)} kB  ${chunk.name}`)
if (chunks.length > LISTED_CHUNKS) console.log(`  and ${String(chunks.length - LISTED_CHUNKS)} smaller`)

if (failures.length > 0) {
  console.error('\nbundle-budget FAILED:')
  for (const failure of failures) console.error(`  - ${failure}`)
  console.error('\nEither shrink the bundle, or raise the number in bundle-budget.json and say why in the commit.')
  process.exit(1)
}

// A warning, not a failure: a lazy route can move a chunk out of the initial payload mid-migration.
const slackKb = budget.initialJsGzipKb - initialKb

if (slackKb > budget.initialJsGzipKb * 0.15) {
  console.warn(`\nbundle-budget: ${String(Number(slackKb.toFixed(1)))} kB of unused INITIAL budget; consider lowering bundle-budget.json.`)
}

console.log('bundle-budget OK')
