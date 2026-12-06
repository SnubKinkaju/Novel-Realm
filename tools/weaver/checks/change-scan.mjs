#!/usr/bin/env node
/**
 * Reads what the unit of work changed and reports what the agent or the owner must hear about. It runs no tool: it
 * reads the two trees of the unit and the guards of `.weaver/project/guards.json`.
 *
 * On the lines the unit added to a code file:
 *
 * - `suppressions-flagged`: a suppression: `@Suppress`, `@SuppressWarnings`, `@SuppressLint`, `noinspection`,
 *   `ktlint-disable`, and on the web client `eslint-disable`, `@ts-expect-error`, `ast-grep-ignore`;
 * - `no-ts-ignore`: `@ts-ignore` or `@ts-nocheck`;
 * - `no-exclusion-comments`: a coverage, duplication or formatting exclusion.
 *
 * On the lines the unit added to a Markdown file or a file under `docs/`:
 *
 * - `no-card-numbers`: a Weaver card named by its number, which only the store of one user knows.
 *
 * On the files the unit changed:
 *
 * - `agent-instructions-flagged`: the agents' instructions;
 * - `dependency-changes-flagged`: a Gradle build or settings file, the version catalog, the Gradle wrapper, the
 *   dependency fields of a `package.json`, a lockfile;
 * - `package-scripts-flagged`: the `scripts` field of a `package.json`;
 * - `new-contributing-guide-flagged`: a file created under `docs/contributing/`;
 * - `protected-files-flagged`: a file that a guard keeps agents from writing, by one of its `writes` globs;
 * - `schema-changes-flagged`: the database schema: a migration, `db/init/`, `db/schema_snapshot.sql`;
 * - `applied-migrations-frozen`: a migration that existed before the unit, edited, moved or removed.
 *
 * Usage, from any folder of the repository:
 *
 *   node tools/weaver/checks/change-scan.mjs
 */
import { existsSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { globToRegExp } from '../lib/glob.mjs'
import { isAddedLine, printFindings, showAt, unitOfWork } from '../lib/unit.mjs'

const GUARDS = '.weaver/project/guards.json'
const CODE_FILE = /\.(kt|kts|java|ts|tsx|js|jsx|mjs|cjs|css)$/

// A directive opens its comment; a comment that only mentions one is prose.
const DIRECTIVE = String.raw`(?:\/\/|\/\*+|\{\/\*)\s*`
const LINE_RULES = [
  {
    rule: 'suppressions-flagged',
    pattern: new RegExp(`${DIRECTIVE}(eslint-disable|@ts-expect-error|ast-grep-ignore|ktlint-disable|noinspection\\b)`),
    message: 'new suppression',
  },
  {
    rule: 'suppressions-flagged',
    pattern: /(?<![\w"'`])@(?:file:)?Suppress(?:Warnings|Lint)?\s*\(/,
    message: 'new suppression',
  },
  {
    rule: 'no-ts-ignore',
    pattern: new RegExp(`${DIRECTIVE}@ts-(ignore|nocheck)\\b`),
    message: '@ts-ignore and @ts-nocheck are refused',
  },
  {
    rule: 'no-exclusion-comments',
    pattern: new RegExp(`${DIRECTIVE}((v8|c8|istanbul)\\s+ignore\\b|jscpd:ignore-(start|end)|prettier-ignore)`),
    message: 'coverage, duplication and formatting exclusions are refused',
  },
]

const DOCUMENT = /(^docs\/|\.md$)/
const DOCUMENT_RULES = [
  {
    rule: 'no-card-numbers',
    pattern: /(?<![\w-])cards?\s*(?::\s*)?#?\s*\d+\b/i,
    message: "a card number means nothing outside one user's Weaver store, and #n names an issue on GitHub: say what the card says",
  },
]

const INSTRUCTIONS = /^(AGENTS\.md|CLAUDE\.md|\.agents\/|docs\/contributing\/)|\/AGENTS\.md$/
const CONTRIBUTING = 'docs/contributing/'
const GRADLE_BUILD = /(^|\/)(build|settings)\.gradle(\.kts)?$/
const VERSION_CATALOG = /(^|\/)gradle\/libs\.versions\.toml$/
const GRADLE_WRAPPER = /(^|\/)gradle\/wrapper\/gradle-wrapper\.(properties|jar)$/
const LOCKFILE = /(^|\/)(package-lock\.json|npm-shrinkwrap\.json|yarn\.lock|pnpm-lock\.yaml|gradle\.lockfile)$/
const MIGRATIONS = 'db/migrations/'
const SCHEMA = /^db\/(init\/|migrations\/|schema_snapshot\.sql$)/
const DEPENDENCY_FIELDS = ['dependencies', 'devDependencies', 'peerDependencies', 'optionalDependencies', 'overrides', 'engines']

function broken(message) {
  console.error(message)
  process.exit(1)
}

/** The guards that name files, each with its `writes` globs; none while the project declares no guard. */
function writeGuards(top) {
  const path = join(top, GUARDS)

  if (!existsSync(path)) return []

  try {
    return Object.entries(JSON.parse(readFileSync(path, 'utf8')))
      .filter(([name]) => name !== '$schema')
      .map(([name, guard]) => ({ name, writes: (guard.writes ?? []).map((glob) => ({ glob, pattern: globToRegExp(glob) })) }))
  } catch (error) {
    return broken(`${GUARDS} could not be read: ${error.message}`)
  }
}

function lineFindings(unit, file, rules) {
  const lines = (showAt(unit, unit.head, file.path) ?? '').split('\n')

  return lines.flatMap((text, index) =>
    isAddedLine(file, index + 1)
      ? rules.filter(({ pattern }) => pattern.test(text)).map(({ rule, message }) => ({
          rule,
          file: file.path,
          line: index + 1,
          message: `${message}: ${text.trim().slice(0, 160)}`,
        }))
      : [],
  )
}

function packageAt(unit, tree, path) {
  try {
    return JSON.parse(showAt(unit, tree, path) ?? '{}') ?? {}
  } catch (error) {
    return broken(
      `${path} is not JSON ${tree === unit.head ? 'after' : 'before'} the unit, so its fields cannot be compared: ${error.message}`,
    )
  }
}

function packageFindings(unit, file) {
  const dependency = (message) => ({ rule: 'dependency-changes-flagged', file: file.path, message })

  if (GRADLE_BUILD.test(file.path)) return [dependency('a Gradle build file changed; the owner approves its plugins and dependencies')]
  if (VERSION_CATALOG.test(file.path)) return [dependency('the version catalog changed; the owner approves the exact libraries and versions')]
  if (GRADLE_WRAPPER.test(file.path)) return [dependency('the Gradle wrapper changed; the owner approves the Gradle version')]
  if (LOCKFILE.test(file.path)) return [dependency('the lockfile changed')]
  if (!file.path.endsWith('package.json')) return []

  const before = packageAt(unit, unit.base, file.oldPath)
  const after = packageAt(unit, unit.head, file.path)
  const differs = (field) => JSON.stringify(before[field]) !== JSON.stringify(after[field])

  return [
    ...DEPENDENCY_FIELDS.filter(differs).map((field) => dependency(`${field} changed`)),
    ...(differs('scripts') ? [{ rule: 'package-scripts-flagged', file: file.path, message: 'the scripts field changed' }] : []),
  ]
}

function instructionFindings(file) {
  return [
    ...(INSTRUCTIONS.test(file.path) && file.status !== 'A'
      ? [{ rule: 'agent-instructions-flagged', file: file.path, message: "the agents' instructions changed" }]
      : []),
    ...(file.status === 'A' && file.path.startsWith(CONTRIBUTING)
      ? [{ rule: 'new-contributing-guide-flagged', file: file.path, message: `a file was created under ${CONTRIBUTING}` }]
      : []),
  ]
}

// A database in service has played every migration that existed before the unit, and `mise db:migrate` replays them
// as they stand: a new migration is the only way to change the schema.
function schemaFindings(file) {
  if (!SCHEMA.test(file.path) && !SCHEMA.test(file.oldPath)) return []

  const changed = { rule: 'schema-changes-flagged', file: file.path, message: 'the database schema changed' }
  const applied = file.status !== 'A' && file.oldPath.startsWith(MIGRATIONS)

  return applied
    ? [
        changed,
        {
          rule: 'applied-migrations-frozen',
          file: file.oldPath,
          message: 'a migration that existed before the unit is never edited, moved or removed: write a new dated one',
        },
      ]
    : [changed]
}

// A file moved out of a protected place is a protected file changed: its old path counts as much as its new one.
function protectedFindings(file, guards) {
  return guards.flatMap(({ name, writes }) => {
    const hit = writes.find(({ pattern }) => pattern.test(file.path) || pattern.test(file.oldPath))

    return hit === undefined
      ? []
      : [{ rule: 'protected-files-flagged', file: file.path, message: `the guard ${name} keeps agents from writing ${hit.glob}` }]
  })
}

const unit = unitOfWork()
const guards = writeGuards(unit.top)
const isProtected = (path) => guards.some(({ writes }) => writes.some(({ pattern }) => pattern.test(path)))
// A protected file is the owner's: its change is reported as such, and its lines are not judged.
const isScanned = (file) => file.status !== 'D' && !isProtected(file.path)
const lineRules = (file) => [...(CODE_FILE.test(file.path) ? LINE_RULES : []), ...(DOCUMENT.test(file.path) ? DOCUMENT_RULES : [])]

printFindings(
  unit.files.flatMap((file) => [
    ...(isScanned(file) ? lineFindings(unit, file, lineRules(file)) : []),
    ...instructionFindings(file),
    ...packageFindings(unit, file),
    ...protectedFindings(file, guards),
    ...schemaFindings(file),
  ]),
)
