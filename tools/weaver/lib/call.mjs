/**
 * What Weaver tells a warning about the tool call it follows. For the `warn` command of a check of
 * `.weaver/project/checks.json`, Weaver sets two variables: the file that lists what the call changed, and the store
 * that holds what each of those files held before the call and holds after it.
 */
import { readFileSync } from 'node:fs'
import { dirname } from 'node:path'
import { git, repositoryPath, storeEnvironment } from './unit.mjs'

const VARIABLES = ['WEAVER_CALL_DIFF', 'WEAVER_GIT_OBJECTS']

/**
 * The call: `files` are the files it changed (`{ status, path, before, after }`, paths from the repository root,
 * `before` and `after` the blobs of the file, null when it was not there), `dir` a folder where a warning may keep what
 * it needs while it runs, and `env` the environment in which git can read those blobs.
 */
export function toolCall() {
  const missing = VARIABLES.filter((name) => !process.env[name])

  if (missing.length > 0) {
    console.error(`This warning is run by Weaver right after a tool call. Not set: ${missing.join(', ')}.`)
    process.exit(2)
  }

  const { WEAVER_CALL_DIFF: diff, WEAVER_GIT_OBJECTS: objects } = process.env
  const files = JSON.parse(readFileSync(diff, 'utf8'))

  return { top: repositoryPath(['--show-toplevel']), dir: dirname(diff), files, env: storeEnvironment(objects) }
}

/** What a file held, by its blob; null for a file that was not there. */
export function contentOf(call, blob) {
  return blob === null ? null : git(call, ['cat-file', 'blob', blob])
}
