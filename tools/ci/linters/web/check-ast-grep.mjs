#!/usr/bin/env node
/**
 * Runs the ast-grep rules (ast-grep/rules) on the source files a change
 * touches, before and after, and fails when a (rule, file) count of an
 * error-level rule grows: a change fails only when it adds a violation, so the
 * existing ones need no stored baseline. Warning-level rules (D9) list their
 * new matches for review.
 *
 * Both versions are copied under temporary roots shaped like apps/web, so that the rules'
 * `files` and `ignores` globs still apply.
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-ast-grep.mjs --base <rev> [--head <rev>] [--json]
 */
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { PROJECT_ROOT, astGrep, changeSet, parseArgs, readAt, report } from './change-set.mjs'

const CONFIG = join(PROJECT_ROOT, 'ast-grep/sgconfig.yml')

function scanVersion(root, entries) {
  for (const { path, content } of entries) {
    mkdirSync(dirname(join(root, path)), { recursive: true })
    writeFileSync(join(root, path), content)
  }

  return entries.length > 0 ? astGrep(['-c', CONFIG, ...entries.map(({ path }) => path)], { cwd: root }) : []
}

function countByRule(matches, rename = (file) => file) {
  const counts = new Map()

  for (const { ruleId, file } of matches) {
    const key = `${ruleId}\t${rename(file)}`

    counts.set(key, (counts.get(key) ?? 0) + 1)
  }

  return counts
}

function scanChange(files, args) {
  const scratch = mkdtempSync(join(tmpdir(), 'check-ast-grep-'))

  try {
    const before = files.filter((file) => file.status !== 'A').map((file) => ({ path: file.from, content: readAt(file.from, args.base) }))
    const after = files.filter((file) => file.status !== 'D').map((file) => ({ path: file.path, content: readAt(file.path, args.head) }))
    const present = (entry) => entry.content !== null

    return {
      before: scanVersion(join(scratch, 'before'), before.filter(present)),
      after: scanVersion(join(scratch, 'after'), after.filter(present)),
    }
  } finally {
    rmSync(scratch, { recursive: true, force: true })
  }
}

const args = parseArgs(process.argv.slice(2))
const files = changeSet({ ...args, paths: ['src'] }).filter((file) => /\.tsx?$/.test(file.path) && !file.path.endsWith('.d.ts'))
const { before, after } = scanChange(files, args)
const renamed = new Map(files.map((file) => [file.from, file.path]))
const previous = countByRule(before, (file) => renamed.get(file) ?? file)
const failures = []
const review = []

for (const [key, count] of countByRule(after)) {
  const [rule, file] = key.split('\t')
  const baseline = previous.get(key) ?? 0

  if (count <= baseline) continue

  const added = files.find((entry) => entry.path === file)?.added ?? new Set()
  const matches = after.filter((match) => match.ruleId === rule && match.file === file)
  const onAddedLines = matches.filter((match) => added.has(match.range.start.line + 1))

  for (const match of onAddedLines.length > 0 ? onAddedLines : matches) {
    const finding = { rule, file, line: match.range.start.line + 1, message: match.message }

    const growth = `${String(baseline)} -> ${String(count)} in this file`

    if (match.severity === 'error') failures.push({ ...finding, message: `${match.message} (${growth})` })
    else review.push(finding)
  }
}

report({ failures, review }, args)
