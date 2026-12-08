#!/usr/bin/env node
// Inventory visual construction in Android features. Report by default; opt into diff or strict for a migrated scope.
import { changeSet, git, listFiles, parseArgs, readAt, report } from './change-set.mjs'
import { additions, inventory } from './feature-design-symbols.mjs'

const feature = 'apps/mobile/app/src/main/java/com/novelrealm/mobile/feature'
const argv = process.argv.slice(2)
function option(flag, fallback) {
  const at = argv.indexOf(flag)
  return at < 0 ? fallback : argv.splice(at, 2)[1]
}
const mode = option('--mode', 'report')
const scope = option('--scope', '')
if (!['report', 'diff', 'strict'].includes(mode) || (scope && !/^[a-z][a-z0-9]*(?:\/[a-z][a-z0-9]*)*$/.test(scope))) {
  throw Error('Expected --mode report|diff|strict and an optional feature-relative --scope')
}
const args = parseArgs(argv)
const folder = scope ? feature + '/' + scope : feature
const paths = [feature]
const changes = changeSet({ ...args, paths })
const changed = new Map(changes.filter((change) => change.status !== 'D').map((change) => [change.path, change]))
const files = new Set(listFiles(args.head, [folder]))
if (!args.head) {
  for (const file of git(['ls-files', '-z', '--others', '--exclude-standard', '--', folder]).split('\0').filter(Boolean)) files.add(file)
}
const review = []
const failures = []
for (const file of [...files].sort()) {
  if (!file.endsWith('.kt')) continue
  const change = changed.get(file)
  const before = change?.from ?? file
  const current = readAt(file, args.head)
  if (current === null) continue
  const after = inventory(current, file)
  const list = mode === 'diff' ? additions(inventory(readAt(before, args.base) ?? '', before), after) : after
  for (const { line, message, ambiguous } of list) {
    const findings = mode === 'report' || ambiguous ? review : failures
    findings.push({ rule: 'KD1', file, line, message })
  }
}
report({ failures, review }, args)
