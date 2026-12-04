/**
 * What Weaver tells a check about the unit of work it judges. Weaver sets four variables for every check of
 * `.weaver/project/checks.json`: the tree the unit started from, the tree it ends with, the store that holds both,
 * and the file that lists what the unit changed.
 */
import { execFileSync, spawnSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { dirname, join, relative, resolve } from 'node:path'

const MAX_BUFFER = 256 * 1024 * 1024
const VARIABLES = ['WEAVER_BASE_TREE', 'WEAVER_HEAD_TREE', 'WEAVER_GIT_OBJECTS', 'WEAVER_UNIT_DIFF']

export function repositoryPath(flags) {
  return execFileSync('git', ['rev-parse', '--path-format=absolute', ...flags], { encoding: 'utf8' }).trim()
}

/** The environment in which git reads what Weaver keeps: its own object store, layered over the repository's. */
export function storeEnvironment(objects) {
  return {
    ...process.env,
    GIT_OPTIONAL_LOCKS: '0',
    GIT_OBJECT_DIRECTORY: objects,
    GIT_ALTERNATE_OBJECT_DIRECTORIES: join(repositoryPath(['--git-common-dir']), 'objects'),
  }
}

/**
 * The unit of work: `base` and `head` are tree ids, `files` the changed files with the new-side line ranges the unit
 * added (`{ status, path, oldPath, added: [[start, end]] }`, paths from the repository root), `dir` a folder of the
 * unit where a check may keep what another one reads, and `env` the environment in which git can read both trees.
 */
export function unitOfWork() {
  const missing = VARIABLES.filter((name) => !process.env[name])

  if (missing.length > 0) {
    console.error(`This check is run by Weaver at the end of a task. Not set: ${missing.join(', ')}.`)
    process.exit(2)
  }

  const { WEAVER_BASE_TREE: base, WEAVER_HEAD_TREE: head, WEAVER_GIT_OBJECTS: objects, WEAVER_UNIT_DIFF: diff } = process.env
  const files = JSON.parse(readFileSync(diff, 'utf8'))

  return { base, head, top: repositoryPath(['--show-toplevel']), dir: dirname(diff), files, env: storeEnvironment(objects) }
}

export function git(unit, args) {
  return execFileSync('git', ['-C', unit.top, '-c', 'core.quotePath=false', ...args], {
    encoding: 'utf8',
    env: unit.env,
    maxBuffer: MAX_BUFFER,
    stdio: ['ignore', 'pipe', 'pipe'],
  })
}

/** A file's content in one of the unit's trees, by its path from the repository root; null when it is not there. */
export function showAt(unit, tree, path) {
  const result = spawnSync('git', ['-C', unit.top, 'show', `${tree}:${path}`], { encoding: 'utf8', env: unit.env, maxBuffer: MAX_BUFFER })

  return result.status === 0 ? result.stdout : null
}

/** Whether the unit added or modified this line of the file. */
export function isAddedLine(file, line) {
  return file.added.some(([start, end]) => line >= start && line <= end)
}

/** A path as Weaver names files: from the repository root, whatever folder the check runs in. */
export function fromTop(unit, path) {
  return relative(unit.top, resolve(process.cwd(), path))
}

/**
 * Hands the verdict to Weaver, which reads it on the last line printed: each finding names a rule of the check, and the
 * level of that rule decides whether it holds the agent, waits for the owner, or goes to the reviewer.
 */
export function printFindings(findings) {
  for (const { rule, file, line, message } of findings) {
    console.error(`${rule}\t${file}${line ? `:${String(line)}` : ''}\t${message.split('\n')[0]}`)
  }

  console.log(JSON.stringify({ findings }))
}
