/**
 * The files that differ between two trees, as Weaver lists the files of a unit of work: each with its status and the
 * new-side line ranges that were added (`{ status, path, oldPath, added: [[start, end]] }`, paths from the repository
 * root).
 */
import { git } from './unit.mjs'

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

/** `repository` is whatever names the repository and how git reads the trees: `{ top, env }`. */
export function changedFiles(repository, base, head) {
  const tokens = git(repository, ['diff', '-z', '--name-status', '-M', '--no-ext-diff', base, head]).split('\0')
  // Pinned so that a user's diff.noprefix or diff.mnemonicPrefix cannot change where a path starts.
  const prefixes = ['-c', 'diff.noprefix=false', '-c', 'diff.mnemonicPrefix=false']
  const ranges = addedRanges(
    git(repository, [...prefixes, 'diff', '-U0', '-M', '--no-color', '--no-ext-diff', '--no-textconv', base, head]),
  )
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
