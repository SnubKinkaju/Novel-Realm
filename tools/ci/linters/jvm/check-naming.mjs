#!/usr/bin/env node
/**
 * File naming gate, on the Kotlin and Java files a change adds or renames in a source set of the project:
 *
 * - N1 — a source file is named in UpperCamelCase after what it declares (`ChapterRepository.kt`), and the folders of
 *   its package are lowercase words with no separator (`data/remote/dto`); a `package-info` keeps its fixed name.
 * - N2 — the files of a role folder, and of the subject packages below it, carry the suffix of their role: `remote/api/*Api`, `remote/dto/*Dto(s)`,
 *   `repository/*Repository`, `controller/*Controller`, `exception/*Exception`.
 * - N3 — with `--role-suffixes <Suffix,...>`, a main source file ends with one of these role words after a subject that
 *   names what it is about (`NovelController`, `LibraryEntryId`); `--role-path <folder>` limits that list to the files
 *   under that folder (`apps/api`). The pair repeats, one per project, so that one run holds each project to its own
 *   list (`--role-suffixes <api roles> --role-path apps/api --role-suffixes <app roles> --role-path apps/mobile`): a file
 *   is judged by the first pair whose folder holds it, and by none when no pair does. A `package-info` is exempt, and
 *   tests keep Q1.
 * - Q1 — a test mirrors an existing source file of its package, in the main set: `FooTest` tests `Foo`, and
 *   `FooRecoveryTest` a scenario of `Foo`. A cross-cutting test that covers no single source file is named `*GateTest`.
 *
 * Usage, from the project or the repository:
 *
 *   node ../../tools/ci/linters/jvm/check-naming.mjs [--role-suffixes <Suffix,...> [--role-path <folder>]]... --base <rev>
 *     [--head <rev>] [--json]
 */
import { changeSet, listFiles, parseArgs, report, SOURCE_FILE, sourceLocation } from './change-set.mjs'

const UPPER_CAMEL = /^[A-Z][A-Za-z0-9]*$/
const PACKAGE_SEGMENT = /^[a-z][a-z0-9]*$/
const TEST_SETS = new Set(['test', 'androidTest'])
const GATE = /GateTest$/
const PACKAGE_INFO = /^package-info\.(java|kt)$/

// The role folders, by the end of their package path, and the suffix each one asks of its files.
// A role folder may group its files into subject packages below it (`remote/api/catalog`): they carry the suffix too.
const SUFFIXES = [
  [/(^|\/)remote\/api(\/[a-z0-9]+)*$/, /Api$/, '*Api'],
  [/(^|\/)remote\/dto(\/[a-z0-9]+)*$/, /Dtos?$/, '*Dto or *Dtos'],
  [/(^|\/)repository(\/[a-z0-9]+)*$/, /Repository$/, '*Repository'],
  [/(^|\/)controller(\/[a-z0-9]+)*$/, /Controller$/, '*Controller'],
  [/(^|\/)exception(\/[a-z0-9]+)*$/, /(Exception|ExceptionHandler)$/, '*Exception'],
]

const stemOf = (name) => name.replace(SOURCE_FILE, '')

function namingProblem(location) {
  const problems = []

  if (!PACKAGE_INFO.test(location.name) && !UPPER_CAMEL.test(stemOf(location.name))) problems.push(`${location.name} is not UpperCamelCase`)

  const segments = location.packagePath.split('/').filter((segment) => segment !== '' && !PACKAGE_SEGMENT.test(segment))

  if (segments.length > 0) problems.push(`package folders not in lowercase words: ${segments.join(', ')}`)

  return problems.length > 0 ? problems.join('; ') : null
}

function suffixProblem(location) {
  if (location.set !== 'main') return null

  const row = SUFFIXES.find(([folder]) => folder.test(location.packagePath))

  if (row === undefined) return null

  const [, suffix, expected] = row

  return suffix.test(stemOf(location.name)) ? null : `${location.packagePath}/${location.name} is not named ${expected}`
}

const holds = (folder, path) => folder === null || path === folder || path.startsWith(`${folder}/`)

function roleProblem(path, location, roles) {
  if (location.set !== 'main' || PACKAGE_INFO.test(location.name)) return null

  const pair = roles.pairs.find(({ folder }) => holds(folder, path))

  if (pair === undefined || pair.suffixes.length === 0) return null

  const stem = stemOf(location.name)

  if (pair.suffixes.some((suffix) => stem.length > suffix.length && stem.endsWith(suffix))) return null

  return `${location.name} ends with no role word after its subject: name it <Subject><Role>, the role one of ${pair.suffixes.join(', ')}`
}

/** The role pairs, each `--role-suffixes` starting one and the `--role-path` after it closing it, and the other arguments. */
function roleOptions(argv) {
  const roles = { pairs: [], rest: [] }

  for (let index = 0; index < argv.length; index += 1) {
    const flag = argv[index]

    if (flag === '--role-suffixes') roles.pairs.push({ suffixes: argv[index + 1].split(',').filter(Boolean), folder: null })
    else if (flag === '--role-path') {
      const pair = roles.pairs.at(-1)

      if (pair === undefined || pair.folder !== null) {
        console.error('usage: --role-path follows the --role-suffixes it limits, once per pair')
        process.exit(2)
      }

      pair.folder = argv[index + 1].replace(/\/+$/, '')
    } else {
      roles.rest.push(flag)
      continue
    }

    index += 1
  }

  return roles
}

function mirrorProblem(location, sources) {
  if (!TEST_SETS.has(location.set)) return null

  const stem = stemOf(location.name)

  if (GATE.test(stem)) return null

  const candidates = sources.get(`${location.module}\u0000${location.packagePath}`) ?? []
  const tested = stem.replace(/Test$/, '')

  if (stem.endsWith('Test') && candidates.some((source) => tested === source || tested.startsWith(source))) return null

  return `${location.name} mirrors no main source of ${location.packagePath || 'the root package'}: name it after the file it tests (FooTest for Foo), or *GateTest when it covers no single file`
}

/** The names of the main source files, by module and package. */
function mainSources(rev) {
  const sources = new Map()

  for (const path of listFiles(rev, ['.']).filter((file) => SOURCE_FILE.test(file))) {
    const location = sourceLocation(path)

    if (location?.set !== 'main') continue

    const key = `${location.module}\u0000${location.packagePath}`

    sources.set(key, [...(sources.get(key) ?? []), stemOf(location.name)])
  }

  return sources
}

const roles = roleOptions(process.argv.slice(2))
const args = parseArgs(roles.rest)
const sources = mainSources(args.head)
const added = changeSet({ ...args, paths: ['.'] })
  .filter((file) => ['A', 'R', 'C'].includes(file.status) && SOURCE_FILE.test(file.path))
  .map((file) => ({ path: file.path, location: sourceLocation(file.path) }))
  .filter(({ location }) => location !== null)

const checks = [
  ['N1', namingProblem],
  ['N2', suffixProblem],
  ['N3', (location, path) => roleProblem(path, location, roles)],
  ['Q1', (location) => mirrorProblem(location, sources)],
]

const failures = added.flatMap(({ path, location }) =>
  checks.map(([rule, check]) => ({ rule, file: path, message: check(location, path) })).filter(({ message }) => message !== null),
)

report({ failures }, args)
