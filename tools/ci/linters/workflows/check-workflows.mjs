#!/usr/bin/env node
/**
 * The GitHub Actions files of `.github/` against the rules of the `workflows` check of `.weaver/project/checks.json`.
 * Three judges in one pass, so that Weaver and CI read one result:
 *
 * - jactionlint (`A-<rule id>`) and zizmor (`Z-<audit>`), as `mise lint:workflows` runs them (external-linters.mjs);
 * - the conventions neither tool enforces as this repository wants them (W1 to W8, conventions.mjs).
 *
 * A change can break a file it does not touch, such as a reusable workflow whose caller it changes: every judge reads
 * the whole of `.github/` at the base and at the head of the change, and a finding fails when the base did not have
 * it. Nothing runs when the change touches nothing under `.github/`. A tool that is not installed is listed for
 * review (T0), and the conventions are still checked.
 *
 *   node tools/ci/linters/workflows/check-workflows.mjs --base <rev> [--head <rev>] [--json]
 *   node tools/ci/linters/workflows/check-workflows.mjs --all [--json]
 *
 * Without --head, the head is the working tree, untracked files included. --all judges every file, as if none existed
 * before. Prints `RULE<TAB>file:line<TAB>message` lines, or `{ failures, review }` with --json, and exits 1 on a failure.
 */
import { spawnSync } from 'node:child_process'
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { conventionFindings } from './conventions.mjs'
import { findTool, jactionlintFindings, zizmorFindings } from './external-linters.mjs'

const MAX_BUFFER = 256 * 1024 * 1024
const SCOPE = '.github'

function git(top, args, encoding = 'utf8') {
  const run = spawnSync('git', ['-C', top, '-c', 'core.quotePath=false', ...args], {
    encoding,
    maxBuffer: MAX_BUFFER,
    env: { ...process.env, GIT_OPTIONAL_LOCKS: '0' },
  })

  if (run.status !== 0) throw new Error(`git ${args.join(' ')}: ${String(run.stderr).trim()}`)

  return run.stdout
}

const lines = (text) => text.split('\0').filter(Boolean)

/** The files of `.github/` at a revision, or in the working tree when `rev` is null, as a map of path to bytes. */
function filesAt(top, rev) {
  const files = new Map()

  if (rev === null) {
    for (const path of lines(git(top, ['ls-files', '-z', '--cached', '--others', '--exclude-standard', '--', SCOPE]))) {
      try {
        files.set(path, readFileSync(join(top, path)))
      } catch {
        // Deleted from the working tree but still in the index.
      }
    }

    return files
  }

  for (const path of lines(git(top, ['ls-tree', '-r', '-z', '--name-only', rev, '--', SCOPE]))) {
    files.set(path, git(top, ['show', `${rev}:${path}`], 'buffer'))
  }

  return files
}

/** Whether the change touches `.github/`: a changed path, or, against the working tree, an untracked one. */
function touchesScope(top, args) {
  const range = args.head ? [args.base, args.head] : [args.base]

  if (git(top, ['diff', '--name-only', '-z', ...range, '--', SCOPE]) !== '') return true

  return !args.head && git(top, ['ls-files', '-z', '--others', '--exclude-standard', '--', SCOPE]) !== ''
}

/** A folder holding a copy of the files and an empty `.git`, by which jactionlint finds the root of the project. */
function snapshot(files) {
  const root = mkdtempSync(join(tmpdir(), 'check-workflows-'))

  mkdirSync(join(root, '.git'))

  for (const [path, bytes] of files) {
    mkdirSync(dirname(join(root, path)), { recursive: true })
    writeFileSync(join(root, path), bytes)
  }

  return root
}

/** Every finding on one side of the change, each with `blocking`, and the tools that could not judge it. */
function judge(files, tools) {
  const findings = []
  const errors = []

  for (const [path, bytes] of files) {
    for (const finding of conventionFindings(path, bytes.toString('utf8'))) findings.push({ ...finding, blocking: true })
  }

  if (files.size === 0) return { findings, errors }

  const root = snapshot(files)

  try {
    for (const result of [
      tools.jactionlint ? jactionlintFindings(tools.jactionlint, root, tools.shellcheck) : null,
      tools.zizmor ? zizmorFindings(tools.zizmor, root) : null,
    ]) {
      if (result?.error) errors.push(result.error)
      findings.push(...(result?.findings ?? []))
    }
  } finally {
    rmSync(root, { recursive: true, force: true })
  }

  return { findings, errors }
}

const keyOf = ({ rule, file, message }) => `${rule}\t${file}\t${message}`

/** The findings of the head the base did not have, counted, so that a second copy of an old finding is new. */
function newFindings(before, after) {
  const seen = new Map()

  for (const finding of before) seen.set(keyOf(finding), (seen.get(keyOf(finding)) ?? 0) + 1)

  return after.filter((finding) => {
    const count = seen.get(keyOf(finding)) ?? 0

    if (count > 0) seen.set(keyOf(finding), count - 1)

    return count === 0
  })
}

function missingTools(tools, file) {
  const missing = []

  if (!tools.jactionlint) missing.push('jactionlint is not installed (mise install): the workflows were not checked by it')
  if (!tools.zizmor) missing.push('zizmor is not installed (mise install): the security of the workflows was not checked')
  if (tools.jactionlint && !tools.shellcheck) missing.push('shellcheck is not installed (mise install): jactionlint did not check the `run:` blocks')

  return missing.map((message) => ({ rule: 'T0', file, message }))
}

function parseArgs(argv) {
  const args = { base: null, head: null, json: false, all: false }

  for (let index = 0; index < argv.length; index++) {
    if (argv[index] === '--base') args.base = argv[++index]
    else if (argv[index] === '--head') args.head = argv[++index]
    else if (argv[index] === '--json') args.json = true
    else if (argv[index] === '--all') args.all = true
  }

  if (!args.all && !args.base) {
    console.error('usage: check-workflows.mjs --base <rev> [--head <rev>] [--json] | --all [--json]')
    process.exit(2)
  }

  return args
}

function report(args, failures, review) {
  if (args.json) {
    console.log(JSON.stringify({ failures, review }))
  } else {
    for (const finding of [...failures, ...review]) console.log(`${finding.rule}\t${finding.file}:${finding.line ?? 1}\t${finding.message}`)
  }

  process.exitCode = failures.length > 0 ? 1 : 0
}

function main() {
  const args = parseArgs(process.argv.slice(2))
  const top = git(process.cwd(), ['rev-parse', '--show-toplevel']).trim()

  if (!args.all && !touchesScope(top, args)) {
    report(args, [], [])
    return
  }

  const tools = { jactionlint: findTool('jactionlint'), zizmor: findTool('zizmor'), shellcheck: findTool('shellcheck') }
  const after = judge(filesAt(top, args.head), tools)
  const before = args.all ? { findings: [] } : judge(filesAt(top, args.base), tools)
  const added = newFindings(before.findings, after.findings)
  const failures = added.filter((finding) => finding.blocking).map(({ blocking, ...finding }) => finding)
  const review = [
    ...added.filter((finding) => !finding.blocking).map(({ blocking, ...finding }) => finding),
    ...missingTools(tools, SCOPE),
    ...after.errors.map((message) => ({ rule: 'T0', file: SCOPE, message })),
  ]

  report(args, failures, review)
}

main()
