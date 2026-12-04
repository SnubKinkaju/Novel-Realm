/**
 * The version and the notes of the next release, from the Conventional Commits since the last tag vX.Y.Z: a breaking
 * change (`feat!:`, or a `BREAKING CHANGE:` footer) bumps the major, a `feat` the minor, anything else the patch. The
 * owner can force the bump. Without a tag, the last version is 1.2.0, the last APK distributed by hand, and the notes
 * say that the release is the first of the Release workflow rather than list the whole history.
 *
 *   node tools/tasks/_lib/release.mjs [--bump auto|patch|minor|major] [--notes <file>]
 *
 * Prints the version, such as 1.3.0, and writes the notes in Markdown to the file. Used by `mise release:next`.
 */
import { execFileSync } from 'node:child_process'
import { writeFileSync } from 'node:fs'
import { parseArgs } from 'node:util'
import { pathToFileURL } from 'node:url'

export const FIRST_BASE = '1.2.0'

const BUMPS = ['auto', 'patch', 'minor', 'major']
const HEADER = /^(?<type>[a-z]+)(?:\((?<scope>[^)]+)\))?(?<bang>!)?: (?<description>.+)$/
const SECTIONS = [
  ['feat', 'Features'],
  ['fix', 'Fixes'],
  ['perf', 'Performance'],
]

/** The parts of a Conventional Commits header, or null for a header that is not one. */
export function parseCommit({ hash, subject, body = '' }) {
  const match = HEADER.exec(subject.trim())

  if (match === null) return null

  const { type, scope, bang, description } = match.groups
  const breaking = bang === '!' || /^BREAKING[ -]CHANGE: /m.test(body)

  return { hash, type, scope: scope ?? null, breaking, description }
}

/** The bump the commits call for: major for a breaking change, minor for a feature, patch otherwise. */
export function bumpOf(commits) {
  if (commits.some((commit) => commit.breaking)) return 'major'

  if (commits.some((commit) => commit.type === 'feat')) return 'minor'

  return 'patch'
}

/** The version after `last` for the bump. */
export function nextVersion(last, bump) {
  const [major, minor, patch] = last.split('.').map(Number)

  switch (bump) {
    case 'major':
      return `${major + 1}.0.0`
    case 'minor':
      return `${major}.${minor + 1}.0`
    case 'patch':
      return `${major}.${minor}.${patch + 1}`
    default:
      throw new Error(`unknown bump "${bump}": one of ${BUMPS.join(', ')}`)
  }
}

/** The notes of the release in Markdown: the features, fixes and performance changes, breaking changes first. */
export function releaseNotes(commits, { first }) {
  if (first) return 'The first release built by the Release workflow.\n'

  const lines = []
  const breaking = commits.filter((commit) => commit.breaking)

  if (breaking.length > 0) lines.push('### Breaking changes', '', ...breaking.map(noteLine), '')

  for (const [type, title] of SECTIONS) {
    const listed = commits.filter((commit) => commit.type === type && !commit.breaking)

    if (listed.length > 0) lines.push(`### ${title}`, '', ...listed.map(noteLine), '')
  }

  if (lines.length === 0) return 'Maintenance only: no feature, fix or performance change.\n'

  return lines.join('\n')
}

function noteLine({ hash, scope, description }) {
  const where = scope === null ? '' : `**${scope}:** `

  return `- ${where}${description} (${hash.slice(0, 7)})`
}

function git(args) {
  return execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim()
}

/** The last release tag reachable from HEAD, or null before the first release. */
function lastTag() {
  try {
    return git(['describe', '--tags', '--abbrev=0', '--match', 'v[0-9]*.[0-9]*.[0-9]*'])
  } catch {
    return null
  }
}

/** The Conventional Commits since the tag, merges left out; the commits whose header is not one are dropped. */
function commitsSince(tag) {
  const range = tag === null ? ['HEAD'] : [`${tag}..HEAD`]
  const log = git(['log', '--no-merges', '--format=%H%x1f%s%x1f%b%x1e', ...range])

  return log
    .split('\x1e')
    .map((record) => record.trim())
    .filter((record) => record !== '')
    .map((record) => {
      const [hash, subject, body] = record.split('\x1f')

      return parseCommit({ hash, subject, body })
    })
    .filter((commit) => commit !== null)
}

function main() {
  const { values } = parseArgs({ options: { bump: { type: 'string', default: 'auto' }, notes: { type: 'string' } } })

  if (!BUMPS.includes(values.bump)) {
    console.error(`--bump must be one of ${BUMPS.join(', ')}, got "${values.bump}".`)
    process.exit(2)
  }

  const tag = lastTag()
  const commits = commitsSince(tag)

  if (tag !== null && commits.length === 0) {
    console.error(`Nothing to release: no commit since ${tag}.`)
    process.exit(1)
  }

  const bump = values.bump === 'auto' ? bumpOf(commits) : values.bump
  const version = nextVersion(tag === null ? FIRST_BASE : tag.slice(1), bump)

  if (values.notes !== undefined) writeFileSync(values.notes, releaseNotes(commits, { first: tag === null }))

  console.log(version)
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) main()
