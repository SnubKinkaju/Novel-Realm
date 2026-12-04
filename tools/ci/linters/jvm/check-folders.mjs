#!/usr/bin/env node
/**
 * Package gate, on the main sources of a Kotlin or Java project:
 *
 * - A11 — the layers under the root package are a closed list (`--layers`), and the only files at the root are its
 *   entry points (`--entries`); a new layer is the owner's decision.
 * - A12 — each layer holds what its name says: an import line a change adds may not reach what its layer must not
 *   depend on (`--forbid <layer>:<package prefix>,...`).
 * - A14 — a package holds at most `--max-files` source files, six by default; past that, its files group into subject
 *   packages.
 * - A15 — a package holds source files or subpackages, not both. The root package keeps its entry points beside its
 *   layers. Optionally, `--module-roots` names packages under the root package, `*` standing for one folder (such as
 *   `module/*`), that may keep files beside the packages of their sub-features; without it, a module root is held to
 *   the rule like any other package.
 *
 * A `package-info.java` or `package-info.kt` declares its package rather than adding a source to it: A14 and A15 do not
 * count it, so a package that holds only its package-info beside its subpackages is not mixed.
 * - A16 — no layer folder (`--forbid-names [<layer>:]<name>,...`, the layer narrowing where the names are refused): a
 *   package that grows splits by sub-feature, not into `controller/`, `service/` or `dto/`.
 * - N7 — no bucket package: util, utils, helper, helpers, common, misc, shared.
 *
 * A14, A15, A16 and N7 judge the files a change adds or renames, so an untouched package that already breaks them never
 * blocks; A11 the files added or renamed too, and A12 the import lines added anywhere in the layer.
 *
 * Usage, from the project:
 *
 *   node ../../tools/ci/linters/jvm/check-folders.mjs --root-package com/novelrealm/mobile --layers data,di,ui \
 *     --entries MainActivity.kt --forbid ui:retrofit2,okhttp3 [--max-files 6] [--module-roots module/*] \
 *     [--forbid-names module:controller,dto] --base <rev> [--head <rev>] [--json]
 */
import { changeSet, listFiles, parseArgs, readAt, report, SOURCE_FILE, sourceLocation } from './change-set.mjs'

const BUCKETS = new Set(['utils', 'util', 'helpers', 'helper', 'common', 'misc', 'shared'])
const DEFAULT_MAX_FILES = 6
const IMPORT = /^\s*import\s+(?:static\s+)?([\w.]+)/
const PACKAGE_INFO = /^package-info\.(java|kt)$/

function layout(argv) {
  const options = { layers: [], entries: [], forbid: new Map(), maxFiles: DEFAULT_MAX_FILES, moduleRoots: [], forbiddenNames: [], rest: [] }

  for (let index = 0; index < argv.length; index += 1) {
    const flag = argv[index]
    const value = argv[index + 1]

    if (flag === '--root-package') options.rootPackage = value
    else if (flag === '--layers') options.layers = value.split(',')
    else if (flag === '--entries') options.entries = value.split(',')
    else if (flag === '--forbid') {
      const [layer, prefixes] = value.split(':')

      options.forbid.set(layer, [...(options.forbid.get(layer) ?? []), ...prefixes.split(',')])
    } else if (flag === '--max-files') options.maxFiles = Number(value)
    else if (flag === '--module-roots') options.moduleRoots = value.split(',').map((pattern) => pattern.split('/'))
    else if (flag === '--forbid-names') {
      const [layer, names] = value.includes(':') ? value.split(':') : [null, value]

      options.forbiddenNames.push(...names.split(',').map((name) => ({ layer, name })))
    } else {
      options.rest.push(flag)
      continue
    }

    index += 1
  }

  if (options.rootPackage === undefined || options.layers.length === 0 || !(Number.isInteger(options.maxFiles) && options.maxFiles > 0)) {
    console.error(
      'usage: check-folders.mjs --root-package <path> --layers <a,b> [--entries <File.kt,...>] [--forbid <layer>:<prefix,...>] [--max-files <n>] [--module-roots <pattern,...>] [--forbid-names [<layer>:]<name,...>] --base <rev> [--head <rev>] [--json]',
    )
    process.exit(2)
  }

  return options
}

/** The main source of a path, with its package from the root package down; null outside it. */
function mainSource(path, rootPackage) {
  const location = SOURCE_FILE.test(path) ? sourceLocation(path) : null

  if (location?.set !== 'main') return null
  if (location.packagePath !== rootPackage && !location.packagePath.startsWith(`${rootPackage}/`)) return null

  const inner = location.packagePath.slice(rootPackage.length + 1)

  return { ...location, folder: `${location.module}/${location.packagePath}`, inner, layer: inner.split('/')[0] }
}

/** The direct source files and subpackages of every package, at one revision. */
function packagesAt(rev, rootPackage) {
  const packages = new Map()
  const entry = (folder) => packages.get(folder) ?? packages.set(folder, { files: new Set(), subfolders: new Set() }).get(folder)

  for (const path of listFiles(rev, ['.'])) {
    const source = mainSource(path, rootPackage)

    if (source === null) continue

    const own = entry(source.folder)

    if (!PACKAGE_INFO.test(source.name)) own.files.add(path)

    const parts = source.folder.split('/')

    for (let depth = 1; depth < parts.length; depth += 1) entry(parts.slice(0, depth).join('/')).subfolders.add(parts.slice(0, depth + 1).join('/'))
  }

  return packages
}

function layerProblem(source, options) {
  if (source.inner === '' || source.packagePath === options.rootPackage) {
    return options.entries.includes(source.name) ? null : `${source.name} sits at the root package, which holds the entry points only (${options.entries.join(', ') || 'none'})`
  }

  return options.layers.includes(source.layer) ? null : `${source.layer}/ is not a layer (${options.layers.join(', ')}); adding one is the owner's decision`
}

function layerFolderProblem(source, options) {
  const segments = source.inner.split('/')
  const refused = options.forbiddenNames.find(({ layer, name }) => (layer === null || layer === source.layer) && segments.includes(name))

  return refused === undefined ? null : `${refused.name}/ is a layer folder: split the package by sub-feature, not by layer`
}

function bucketProblem(source) {
  const bucket = source.inner.split('/').find((segment) => BUCKETS.has(segment))

  return bucket === undefined ? null : `${bucket}/ names no subject; name the package after what its files are about`
}

function sizeProblem(source, head, options) {
  if (PACKAGE_INFO.test(source.name)) return null

  const files = head.get(source.folder)?.files.size ?? 0

  return files > options.maxFiles ? `${source.packagePath}/ holds ${String(files)} source files, limit ${String(options.maxFiles)}: group them into subject packages` : null
}

/** Whether a package folder is a module root, which may hold files beside its subpackages. */
function isModuleRoot(folder, source, options) {
  const prefix = `${source.module}/${options.rootPackage}/`

  if (!folder.startsWith(prefix)) return false

  const segments = folder.slice(prefix.length).split('/')

  return options.moduleRoots.some((pattern) => pattern.length === segments.length && pattern.every((part, index) => part === '*' || part === segments[index]))
}

function mixingProblem(source, head, base, options) {
  if (source.packagePath === options.rootPackage) return null
  if (!PACKAGE_INFO.test(source.name) && !isModuleRoot(source.folder, source, options) && (head.get(source.folder)?.subfolders.size ?? 0) > 0) {
    return `${source.packagePath}/ has subpackages, so its files belong in them`
  }

  const parts = source.folder.split('/')

  for (let depth = parts.length - 1; depth > 0; depth -= 1) {
    const parent = parts.slice(0, depth).join('/')
    const created = parts.slice(0, depth + 1).join('/')

    if (parent.endsWith(options.rootPackage)) break
    if (isModuleRoot(parent, source, options)) continue
    if (!base.has(created) && (head.get(parent)?.files.size ?? 0) > 0) return `${created}/ is a new package beside the files of ${parent}/; move them into subpackages too`
  }

  return null
}

function importProblems(file, source, options, head) {
  const prefixes = options.forbid.get(source.layer) ?? []
  const lines = prefixes.length === 0 ? [] : (readAt(file.path, head) ?? '').split('\n')

  return lines.flatMap((text, index) => {
    const imported = IMPORT.exec(text)?.[1]
    const prefix = imported === undefined || !file.added.has(index + 1) ? undefined : prefixes.find((forbidden) => imported === forbidden || imported.startsWith(`${forbidden}.`))

    return prefix === undefined ? [] : [{ rule: 'A12', file: file.path, line: index + 1, message: `${source.layer}/ does not depend on ${prefix}: ${imported}` }]
  })
}

const options = layout(process.argv.slice(2))
const args = parseArgs(options.rest)
const head = packagesAt(args.head, options.rootPackage)
const base = packagesAt(args.base, options.rootPackage)
const changed = changeSet({ ...args, paths: ['.'] })
  .filter((file) => file.status !== 'D')
  .map((file) => ({ file, source: mainSource(file.path, options.rootPackage) }))
  .filter(({ source }) => source !== null)

const placed = [
  ['A11', (source) => layerProblem(source, options)],
  ['N7', bucketProblem],
  ['A14', (source) => sizeProblem(source, head, options)],
  ['A15', (source) => mixingProblem(source, head, base, options)],
  ['A16', (source) => layerFolderProblem(source, options)],
]

const failures = [
  ...changed
    .filter(({ file }) => ['A', 'R', 'C'].includes(file.status))
    .flatMap(({ file, source }) => placed.map(([rule, check]) => ({ rule, file: file.path, message: check(source) })).filter(({ message }) => message !== null)),
  ...changed.flatMap(({ file, source }) => importProblems(file, source, options, args.head)),
]

report({ failures }, args)
