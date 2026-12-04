/**
 * Shared by the diff checks of the web client (check-naming, check-folders, check-comments, check-english,
 * check-test-counts, check-assertions, check-ast-grep). A check runs from `apps/web`, and every path it reads or reports
 * is relative to that folder; it takes TypeScript and ast-grep from the web client's own `node_modules`.
 *
 * A change is the difference between two states of the web client: `--base`, a commit or tree, and `--head`, a commit
 * or tree, or the tracked working tree when omitted. The end-of-task hook passes two snapshot trees.
 *
 * Every check prints `RULE<TAB>file:line<TAB>message` lines, or one JSON object with --json, and exits 1 when it has a
 * failure. Review items are listed for the reviewer and never fail.
 */
import { spawnSync } from 'node:child_process'
import { createRequire } from 'node:module'
import { join } from 'node:path'

export const PROJECT_ROOT = process.cwd()

const MAX_BUFFER = 256 * 1024 * 1024
const AST_GREP = join(PROJECT_ROOT, 'node_modules/.bin/ast-grep')

// Pinned so that a user's diff.noprefix, diff.external or core.quotePath cannot change the output.
const PINNED = ['-c', 'core.quotePath=false', '-c', 'diff.noprefix=false', '-c', 'diff.mnemonicPrefix=false']

export function git(args) {
  const result = spawnSync('git', ['-C', PROJECT_ROOT, ...PINNED, ...args], {
    encoding: 'utf8',
    maxBuffer: MAX_BUFFER,
    env: { ...process.env, GIT_OPTIONAL_LOCKS: '0' },
  })

  if (result.status !== 0) throw new Error(`git ${args.join(' ')}: ${result.stderr.trim()}`)

  return result.stdout
}

function listChanges(range, paths) {
  const tokens = git(['diff', '-z', '--relative', '--name-status', '-M', '--no-ext-diff', ...range, '--', ...paths]).split('\0')
  const files = new Map()

  for (let index = 0; index < tokens.length && tokens[index]; ) {
    const status = tokens[index][0]
    const from = tokens[index + 1]
    const renamed = status === 'R' || status === 'C'
    const path = renamed ? tokens[index + 2] : from

    files.set(path, { status, path, from, added: new Set() })
    index += renamed ? 3 : 2
  }

  return files
}

function markAddedLines(files, range, paths) {
  const diff = git(['diff', '--relative', '-U0', '-M', '--no-color', '--no-ext-diff', '--no-textconv', ...range, '--', ...paths])
  let current = null

  for (const line of diff.split('\n')) {
    if (line.startsWith('+++ ')) {
      current = files.get(line.slice(6)) ?? null
      continue
    }

    const hunk = /^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@/.exec(line)

    if (!hunk || !current) continue

    const start = Number(hunk[1])
    const count = hunk[2] === undefined ? 1 : Number(hunk[2])

    for (let number = start; number < start + count; number += 1) current.added.add(number)
  }
}

/** The files a change touches, relative to the web client, with the new-side line numbers it adds or modifies. */
export function changeSet({ base, head, paths }) {
  const range = head ? [base, head] : [base]
  const files = listChanges(range, paths)

  markAddedLines(files, range, paths)
  // Scratch patch of web-base: the working tree's untracked files count as added, as the end-of-task snapshot holds them.
  if (!head) {
    for (const path of git(['ls-files', '-z', '--others', '--exclude-standard', '--', ...paths]).split('\0').filter(Boolean)) {
      const lines = (readAt(path) ?? '').split('\n').length
      files.set(path, { status: 'A', path, from: path, added: new Set(Array.from({ length: lines }, (_, index) => index + 1)) })
    }
  }

  return [...files.values()]
}

/** A file's content at a commit or tree, or in the working tree when `rev` is omitted; null when absent. */
export function readAt(path, rev) {
  const result = rev
    ? spawnSync('git', ['-C', PROJECT_ROOT, 'show', `${rev}:./${path}`], {
        encoding: 'utf8',
        maxBuffer: MAX_BUFFER,
        env: { ...process.env, GIT_OPTIONAL_LOCKS: '0' },
      })
    : spawnSync('cat', ['--', path], { cwd: PROJECT_ROOT, encoding: 'utf8', maxBuffer: MAX_BUFFER })

  return result.status === 0 ? result.stdout : null
}

/** The paths of the web client at a commit or tree, or the tracked files when `rev` is omitted. */
export function listFiles(rev, paths) {
  if (rev) return git(['ls-tree', '-r', '-z', '--name-only', rev, '--', ...paths]).split('\0').filter(Boolean)
  const deleted = new Set(git(['ls-files', '-z', '--deleted', '--', ...paths]).split('\0'))

  return git(['ls-files', '-z', '--cached', '--others', '--exclude-standard', '--', ...paths]).split('\0').filter((path) => path && !deleted.has(path))
}

export function parseArgs(argv) {
  const args = { paths: [], json: false }

  for (let index = 0; index < argv.length; index += 1) {
    const flag = argv[index]

    if (flag === '--base' || flag === '--head') args[flag.slice(2)] = argv[++index]
    else if (flag === '--json') args.json = true
    else args.paths.push(flag)
  }

  if (!args.base) {
    console.error('usage: node <check>.mjs --base <rev> [--head <rev>] [--json] [paths...], from apps/web')
    process.exit(2)
  }

  return args
}

/** Prints the findings and sets the exit code: 1 when any failure, 0 otherwise. */
export function report({ failures, review = [] }, { json }) {
  if (json) {
    console.log(JSON.stringify({ failures, review }))
  } else {
    for (const { rule, file, line, message } of [...failures, ...review]) {
      console.log(`${rule}\t${file}${line ? `:${String(line)}` : ''}\t${message.split('\n')[0]}`)
    }
  }

  process.exitCode = failures.length > 0 ? 1 : 0
}

/** Runs ast-grep with a config or inline rules and returns its JSON matches. */
export function astGrep(args, { input, cwd = PROJECT_ROOT } = {}) {
  const result = spawnSync(AST_GREP, ['scan', '--json=stream', ...args], { cwd, input, encoding: 'utf8', maxBuffer: MAX_BUFFER })

  if (result.status !== 0 && result.status !== 1) throw new Error(`ast-grep: ${result.stderr.trim()}`)

  return result.stdout
    .split('\n')
    .filter(Boolean)
    .map((line) => JSON.parse(line))
}

/** The matches of an inline rule in one TypeScript or TSX source. */
export function matchSource(source, rule) {
  return astGrep(['--stdin', '--inline-rules', rule], { input: source })
}

/** The TypeScript the web client has installed. */
export function typescript() {
  return createRequire(join(PROJECT_ROOT, 'package.json'))('typescript')
}
