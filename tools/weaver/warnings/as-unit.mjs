#!/usr/bin/env node
/**
 * Gives a warning the verdict a check of the end of a task would give of one tool call. It presents the call to the
 * check as a unit of work, then runs the command after `--`, which is the `judge` of the check:
 *
 *   node tools/weaver/warnings/as-unit.mjs --created -- node tools/weaver/checks/diff-check.mjs -- node check-naming.mjs
 *
 * The unit starts from what the project held before the call and ends with what it holds after it. Both trees are right
 * for the folder this script is started from and for the files of the call; the rest of the project is as `HEAD` has
 * it. With `--created`, the command only runs when the call created a file: a check of names and places has nothing to
 * say of an edit.
 *
 * What the command prints and how it ends are passed on as they are.
 */
import { spawnSync } from 'node:child_process'
import { mkdirSync, rmSync, writeFileSync } from 'node:fs'
import { join, relative } from 'node:path'
import { toolCall } from '../lib/call.mjs'
import { changedFiles } from '../lib/changed-files.mjs'
import { git } from '../lib/unit.mjs'

const CREATED = '--created'
const REGULAR_FILE = '100644'

const separator = process.argv.indexOf('--')
const options = separator === -1 ? [] : process.argv.slice(2, separator)
const [command, ...args] = separator === -1 ? [] : process.argv.slice(separator + 1)

if (command === undefined || options.some((option) => option !== CREATED)) {
  console.error(`usage: node tools/weaver/warnings/as-unit.mjs [${CREATED}] -- <command> [arguments ...]`)
  process.exit(2)
}

const call = toolCall()

// Weaver reads the last line printed by a check that gives findings, and the exit status of the others: this tells
// both that nothing is wrong.
if (options.includes(CREATED) && !call.files.some((file) => file.status === 'A')) {
  console.log(JSON.stringify({ findings: [] }))
  process.exit(0)
}

const scratch = join(call.dir, `call-as-unit-${String(process.pid)}`)
// An index of its own: the one of the repository is the owner's, and another warning may run at the same moment.
const index = { top: call.top, env: { ...call.env, GIT_INDEX_FILE: join(scratch, 'index') } }

function hasCommit() {
  return spawnSync('git', ['-C', call.top, 'rev-parse', '--verify', '--quiet', 'HEAD'], { stdio: 'ignore' }).status === 0
}

function modeOf(path) {
  return git(index, ['ls-files', '--stage', '--', path]).split(' ')[0] || REGULAR_FILE
}

// The index with each file of the call as it was `before` it or as it is `after` it, as a tree.
function treeWith(side) {
  for (const file of call.files) {
    if (file[side] === null) git(index, ['update-index', '--force-remove', '--', file.path])
    else git(index, ['update-index', '--add', '--cacheinfo', `${modeOf(file.path)},${file[side]},${file.path}`])
  }

  return git(index, ['write-tree']).trim()
}

mkdirSync(scratch, { recursive: true })

try {
  if (hasCommit()) git(index, ['read-tree', 'HEAD'])

  git(index, ['add', '--all', '--', relative(call.top, process.cwd()) || '.'])

  const head = treeWith('after')
  const base = treeWith('before')
  const diff = join(scratch, 'unit-diff.json')

  writeFileSync(diff, JSON.stringify(changedFiles(index, base, head)))

  const run = spawnSync(command, args, {
    stdio: 'inherit',
    env: { ...process.env, WEAVER_BASE_TREE: base, WEAVER_HEAD_TREE: head, WEAVER_UNIT_DIFF: diff },
  })

  if (run.error !== undefined) console.error(`${command} did not start: ${run.error.message}`)

  process.exitCode = run.status ?? 1
} finally {
  rmSync(scratch, { recursive: true, force: true })
}
