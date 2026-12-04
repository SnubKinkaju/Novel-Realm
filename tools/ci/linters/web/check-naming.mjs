#!/usr/bin/env node
/**
 * File naming gate, on the files a change adds or renames:
 *
 * - N1 — kebab-case segments, dots allowed between them (`use-cell.queries.ts`).
 * - N2 — the files of the kind folders of a feature, a module or a component carry a suffix of their folder, the
 *   table SUFFIXES below, which is the one list of them (the guides name the check, not the suffixes); a route
 *   module of `pages/` is a `*.page.tsx`, which check-folders (A12) holds.
 * - Q1 — a unit test mirrors an existing source file. A scenario beside the
 *   mirrored test (`use-cell-detail.recovery.test.tsx`) and a cross-cutting
 *   `*.gate.test.ts` are allowed.
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-naming.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, listFiles, parseArgs, report } from './change-set.mjs'

const KEBAB = /^[a-z0-9]+(-[a-z0-9]+)*$/
const TOOL_FOLDERS = new Set(['__tests__', '__mocks__', '__snapshots__'])
// Names set by another authority than the codebase.
const N1_EXEMPT = [/(^|\/)(README|AGENTS|CHANGELOG)\.md$/]

const SUFFIXES = {
  hooks: [/^use-[a-z0-9-]+\.tsx?$/, /^[a-z0-9-]+\.queries\.tsx?$/, /^[a-z0-9-]+\.mutations\.tsx?$/],
  lib: [/^[a-z0-9-]+\.(helpers|mappers|formatters|schema|service)\.ts$/],
  types: [/^[a-z0-9-]+\.types\.ts$/],
  constants: [/^[a-z0-9-]+\.constants\.ts$/],
  state: [/^[a-z0-9-]+\.context\.ts$/, /^[a-z0-9-]+\.provider\.tsx$/, /^[a-z0-9-]+\.storage\.ts$/],
}

function kebabProblem(path) {
  if (N1_EXEMPT.some((pattern) => pattern.test(path))) return null

  const parts = path
    .split('/')
    .filter((segment) => !TOOL_FOLDERS.has(segment))
    .flatMap((segment) => segment.split('.'))
    .filter((part) => part !== '' && !KEBAB.test(part))

  return parts.length > 0 ? `not kebab-case: ${parts.join(', ')}` : null
}

// A feature, a module or a component, then any subject folders, then the kind folder: `cell-detail/signals/plot/hooks/`.
const TYPED = /^src\/(?:features\/[^/]+|modules|components)\/(?:[^/]+\/)+?(hooks|lib|types|constants|state)\/(.+)$/

function suffixProblem(path) {
  const match = TYPED.exec(path)

  if (!match) return null

  const [, folder, name] = match

  // A folder inside a kind folder is the folder gate's to report (A17).
  if (name.includes('/')) return null

  return SUFFIXES[folder].some((pattern) => pattern.test(name)) ? null : `${folder}/${name} matches no suffix of the ${folder}/ row`
}

function mirrorProblem(path, sources) {
  const match = /^__tests__\/unit\/(.+)\.test\.tsx?$/.exec(path)

  if (!match) return null

  const stem = match[1]
  const mirrors = (candidate) => sources.has(`src/${candidate}.ts`) || sources.has(`src/${candidate}.tsx`)
  const scenario = /^(.+)\.[a-z0-9-]+$/.exec(stem)

  if (mirrors(stem) || stem.endsWith('.gate') || (scenario && mirrors(scenario[1]))) return null

  return `mirrors no src/${stem}.ts(x); a cross-cutting test is named *.gate.test.ts`
}

const args = parseArgs(process.argv.slice(2))
const sources = new Set(listFiles(args.head, ['src']))
const added = changeSet({ ...args, paths: ['src', '__tests__'] }).filter((file) => ['A', 'R', 'C'].includes(file.status))
const checks = [
  ['N1', kebabProblem],
  ['N2', suffixProblem],
  ['Q1', (path) => mirrorProblem(path, sources)],
]

const failures = added.flatMap(({ path }) =>
  checks.map(([rule, check]) => ({ rule, file: path, message: check(path) })).filter(({ message }) => message !== null),
)

report({ failures }, args)
