#!/usr/bin/env node
// Markdown gate over the guides: docs apart from audits and decisions, and the READMEs of the root, the apps and tools.
//   M2 (glyphs) and M3 (hard wraps) check the lines a change adds, so existing violations never fail.
//   M4 (commands) checks every guide, since a command can vanish without its guide changing, and fails on the problems
//   the base did not have.
// Usage: node tools/ci/linters/markdown/check-markdown.mjs --base <rev> [--head <rev>] [--json]
//        node tools/ci/linters/markdown/check-markdown.mjs --all [--json]   (every line: the migration's inventory)
import { spawnSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { commandChecker, commandsIn } from './commands.mjs'
import { glyphFindings } from './glyphs.mjs'
import { hardWrapFindings } from './hard-wrap.mjs'

const REPO = join(dirname(fileURLToPath(import.meta.url)), '../../../..')
const SCOPE = ['docs', 'README.md', 'apps/api/README.md', 'apps/mobile/README.md', 'apps/web/README.md', 'apps/web/ROADMAP.md', 'tools']
const OUT_OF_SCOPE = /^docs\/(audits|decisions)\//

function git(args) {
  const result = spawnSync('git', ['-C', REPO, '-c', 'core.quotePath=false', ...args], {
    encoding: 'utf8',
    maxBuffer: 64 * 1024 * 1024,
    env: { ...process.env, GIT_OPTIONAL_LOCKS: '0' },
  })

  if (result.status !== 0) throw new Error(`git ${args.join(' ')}: ${result.stderr.trim()}`)

  return result.stdout
}

const inScope = (path) => path.endsWith('.md') && !OUT_OF_SCOPE.test(path)

function guides(rev) {
  return git(rev ? ['ls-tree', '-r', '-z', '--name-only', rev, '--', ...SCOPE] : ['ls-files', '-z', '--', ...SCOPE])
    .split('\0')
    .filter((path) => path && inScope(path))
}

// A reader of repository files at a revision, or in the working tree.
function reader(rev) {
  if (!rev) return (path) => (existsSync(join(REPO, path)) ? readFileSync(join(REPO, path), 'utf8') : null)

  return (path) => {
    const result = spawnSync('git', ['-C', REPO, 'show', `${rev}:${path}`], { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 })

    return result.status === 0 ? result.stdout : null
  }
}

// The command problems of the guides at a revision, as `file<TAB>command<TAB>problem` keys with their lines.
function commandProblems(rev) {
  const read = reader(rev)
  const exists = commandChecker(read)
  const problems = new Map()

  for (const path of guides(rev)) {
    for (const { line, command } of commandsIn(read(path) ?? '')) {
      const problem = exists(command)

      if (problem) problems.set(`${path}\t${command}\t${problem}`, { rule: 'M4', file: path, line, message: `${command}: ${problem}` })
    }
  }

  return problems
}

// Changed guides with their added line numbers, from `git diff -U0`.
function changedGuides(base, head) {
  const diff = git([
    'diff',
    '-U0',
    '--no-color',
    '--no-ext-diff',
    '--src-prefix=a/',
    '--dst-prefix=b/',
    base,
    ...(head ? [head] : []),
    '--',
    ...SCOPE,
  ])
  const changed = new Map()
  let current = null

  for (const line of diff.split('\n')) {
    if (line.startsWith('+++ ')) {
      const path = line.slice(6)

      current = line !== '+++ /dev/null' && inScope(path) ? path : null
      if (current) changed.set(current, new Set())
      continue
    }

    const hunk = /^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@/.exec(line)

    if (!hunk || !current) continue

    const start = Number(hunk[1])
    const count = hunk[2] === undefined ? 1 : Number(hunk[2])

    for (let number = start; number < start + count; number += 1) changed.get(current).add(number)
  }

  return changed
}

function parseArgs(argv) {
  const args = { json: argv.includes('--json'), all: argv.includes('--all') }

  for (const flag of ['--base', '--head']) {
    const index = argv.indexOf(flag)

    if (index >= 0) args[flag.slice(2)] = argv[index + 1]
  }

  if (!args.all && !args.base) {
    console.error('usage: check-markdown.mjs --base <rev> [--head <rev>] [--json] | --all [--json]')
    process.exit(2)
  }

  return args
}

const args = parseArgs(process.argv.slice(2))
const readHead = reader(args.head)
const targets = args.all ? new Map(guides().map((path) => [path, null])) : changedGuides(args.base, args.head)
const failures = []

for (const [path, added] of targets) {
  const text = readHead(path) ?? ''
  const isChanged = added ? (line) => added.has(line) : () => true

  for (const finding of glyphFindings(text, isChanged)) failures.push({ rule: 'M2', file: path, ...finding })
  for (const finding of hardWrapFindings(text, isChanged)) failures.push({ rule: 'M3', file: path, ...finding })
}

const before = args.all ? new Map() : commandProblems(args.base)

for (const [key, problem] of commandProblems(args.head)) {
  if (!before.has(key)) failures.push(problem)
}

if (args.json) {
  console.log(JSON.stringify({ failures, review: [] }))
} else {
  for (const { rule, file, line, message } of failures) console.log(`${rule}\t${file}:${String(line)}\t${message}`)
}

process.exitCode = failures.length > 0 ? 1 : 0
