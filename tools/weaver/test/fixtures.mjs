/**
 * A repository in a temporary folder with one unit of work in it, told to a check the way Weaver tells it: `base` is
 * committed, `head` is the working tree after the unit, and each is a map from a path to its text (null removes it).
 */
import { execFileSync } from 'node:child_process'
import { existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'

const IDENTITY = ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false']

function write(top, files) {
  for (const [path, text] of Object.entries(files)) {
    if (text === null) {
      rmSync(join(top, path), { force: true })
      continue
    }

    mkdirSync(dirname(join(top, path)), { recursive: true })
    writeFileSync(join(top, path), text)
  }
}

function addedRanges(patch) {
  const ranges = new Map()
  let path = null

  for (const line of patch.split('\n')) {
    if (line.startsWith('+++ ')) path = line === '+++ /dev/null' ? null : line.slice(6)

    const hunk = /^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@/.exec(line)
    const count = hunk?.[2] === undefined ? 1 : Number(hunk[2])

    if (hunk && path !== null && count > 0) ranges.set(path, [...(ranges.get(path) ?? []), [Number(hunk[1]), Number(hunk[1]) + count - 1]])
  }

  return ranges
}

function changedFiles(git, base, head) {
  const tokens = git(['diff', '-z', '--name-status', '-M', base, head]).split('\0')
  const ranges = addedRanges(git(['diff', '-U0', '-M', '--no-color', base, head]))
  const files = []

  for (let index = 0; index < tokens.length && tokens[index]; ) {
    const status = tokens[index][0]
    const renamed = status === 'R' || status === 'C'
    const oldPath = tokens[index + 1]
    const path = renamed ? tokens[index + 2] : oldPath

    files.push({ status, path, oldPath, added: ranges.get(path) ?? [] })
    index += renamed ? 3 : 2
  }

  return files
}

export function unitFixture(base, head) {
  const top = mkdtempSync(join(tmpdir(), 'weaver-check-'))
  const objects = join(top, '.git/weaver/objects')
  const diff = join(top, '.git/weaver/unit/unit-diff.json')
  const plain = (args, env = process.env) => execFileSync('git', ['-C', top, ...IDENTITY, ...args], { encoding: 'utf8', env })

  plain(['init', '-q'])
  write(top, base)
  plain(['add', '-A'])
  plain(['commit', '-q', '--allow-empty', '-m', 'base'])
  write(top, head)
  mkdirSync(objects, { recursive: true })
  mkdirSync(dirname(diff), { recursive: true })

  const store = { ...process.env, GIT_OBJECT_DIRECTORY: objects, GIT_ALTERNATE_OBJECT_DIRECTORIES: join(top, '.git/objects') }
  const snapshot = (args) => plain(args, { ...store, GIT_INDEX_FILE: join(top, '.git/weaver/index') })
  const baseTree = plain(['rev-parse', 'HEAD^{tree}']).trim()

  snapshot(['read-tree', 'HEAD'])
  snapshot(['add', '-A'])

  const headTree = snapshot(['write-tree']).trim()
  const files = changedFiles((args) => plain(args, store), baseTree, headTree)

  writeFileSync(diff, JSON.stringify(files))

  return {
    top,
    files,
    env: { ...process.env, WEAVER_BASE_TREE: baseTree, WEAVER_HEAD_TREE: headTree, WEAVER_GIT_OBJECTS: objects, WEAVER_UNIT_DIFF: diff },
    remove: () => rmSync(top, { recursive: true, force: true }),
  }
}

/**
 * A repository in a temporary folder with one tool call in it, told to a warning the way Weaver tells it. `committed`
 * is what `HEAD` holds, `earlier` what the task wrote before the call, and `call` what the call wrote; each is a map
 * from a path to its text (null removes it).
 */
export function callFixture({ committed = {}, earlier = {}, call }) {
  const top = mkdtempSync(join(tmpdir(), 'weaver-warning-'))
  const objects = join(top, '.git/weaver/objects')
  const diff = join(top, '.git/weaver/sessions/s/call-diff-1.json')
  const plain = (args, env = process.env) => execFileSync('git', ['-C', top, ...IDENTITY, ...args], { encoding: 'utf8', env })
  const store = { ...process.env, GIT_OBJECT_DIRECTORY: objects, GIT_ALTERNATE_OBJECT_DIRECTORIES: join(top, '.git/objects') }
  const blobOf = (path) => (existsSync(join(top, path)) ? plain(['hash-object', '-w', '--', path], store).trim() : null)
  const statusOf = (before, after) => (after === null ? 'D' : before === null ? 'A' : 'M')

  plain(['init', '-q'])
  write(top, committed)
  plain(['add', '-A'])
  plain(['commit', '-q', '--allow-empty', '-m', 'base'])
  write(top, earlier)
  mkdirSync(objects, { recursive: true })
  mkdirSync(dirname(diff), { recursive: true })

  const before = new Map(Object.keys(call).map((path) => [path, blobOf(path)]))

  write(top, call)

  const files = Object.keys(call).map((path) => ({
    status: statusOf(before.get(path), blobOf(path)),
    path,
    before: before.get(path),
    after: blobOf(path),
  }))

  writeFileSync(diff, JSON.stringify(files))

  return {
    top,
    files,
    env: { ...process.env, WEAVER_CALL_DIFF: diff, WEAVER_GIT_OBJECTS: objects },
    remove: () => rmSync(top, { recursive: true, force: true }),
  }
}

/** Runs a check of tools/weaver/checks in the fixture and returns what Weaver would read. */
export function runCheck(fixture, script, args = [], cwd = fixture.top) {
  try {
    const stdout = execFileSync(process.execPath, [script, ...args], {
      cwd,
      encoding: 'utf8',
      env: fixture.env,
      stdio: ['ignore', 'pipe', 'pipe'],
    })

    return { code: 0, findings: JSON.parse(stdout.trim().split('\n').at(-1)).findings, stdout }
  } catch (error) {
    return { code: error.status, findings: null, stdout: `${error.stdout ?? ''}${error.stderr ?? ''}` }
  }
}
