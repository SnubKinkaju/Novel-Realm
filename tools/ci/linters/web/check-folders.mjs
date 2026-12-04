#!/usr/bin/env node
/**
 * Folder gate, on the source files a change adds or renames under src/:
 *
 * - A4 — an index.ts sits only at the root of a feature or a module, a depth ast-grep's globs cannot anchor.
 * - A11 — the layers under src/ are a closed list; a new one is the owner's decision.
 * - A12 — pages/ holds route modules only, and lib/ holds no JSX.
 * - A14 — a folder holds at most six source files besides its index.ts; past that, its files group into subjects. The
 *   shadcn primitives of components/primitives/ follow the layout of the shadcn CLI, which vendors them there.
 * - A15 — a folder holds source files or subfolders, not both, apart from its index.ts entry.
 * - A17 — one name per kind of folder everywhere but lib/ (`ui/`, never `components/`), and inside a feature, a module
 *   or a component: the kinds are a closed list, a kind folder holds files only, and a level holds kinds or subjects,
 *   never both. Inside a feature or a module, every file but the unit's own index.ts sits in a kind folder.
 * - N7 — no bucket folder: utils, util, helpers, helper, common, misc, shared.
 *
 * A folder that already breaks a rule only fails once a change adds to it, so an untouched folder never blocks.
 *
 * Usage, from apps/web: node ../../tools/ci/linters/web/check-folders.mjs --base <rev> [--head <rev>] [--json]
 */
import { changeSet, listFiles, parseArgs, report } from './change-set.mjs'

const LAYERS = new Set(['app', 'assets', 'components', 'features', 'hooks', 'lib', 'modules', 'pages', 'styles'])
// Static files and stylesheets follow their tool's layout, not ours.
const UNSHAPED_LAYERS = new Set(['assets', 'styles'])
// Folders a tool fills, exempt from the size limit: the primitives the shadcn CLI vendors.
const UNSIZED = new Set(['src/components/primitives'])
const BUCKETS = new Set(['utils', 'util', 'helpers', 'helper', 'common', 'misc', 'shared'])
const MAX_FILES = 6
// The one file at the root of src/: the entry index.html loads.
const ENTRY = 'src/main.tsx'
const KINDS = new Set(['ui', 'hooks', 'lib', 'types', 'constants', 'state'])
// Singular forms too: a lone `context/` is as much a kind as `contexts/`, and hides its file from N2.
const SYNONYMS = {
  components: 'ui',
  component: 'ui',
  contexts: 'state',
  context: 'state',
  providers: 'state',
  provider: 'state',
  storage: 'state',
  hook: 'hooks',
  type: 'types',
  constant: 'constants',
}

const isSource = (path) => /\.tsx?$/.test(path) && !path.endsWith('.d.ts')
const isEntry = (path) => path.endsWith('/index.ts')
const folderOf = (path) => path.slice(0, path.lastIndexOf('/'))
const layerOf = (path) => path.split('/')[1]

// Where the files of a feature or a module start in a path's segments: after features/<domain>/<feature>/ or
// modules/<module>/.
const UNIT_FILES = { features: 4, modules: 3 }

/** Where the inside of a feature, a module or a component starts in a path's segments; null elsewhere. */
function unitStart(parts) {
  if (parts[1] === 'features') return parts.length > 5 ? 4 : null
  if (parts[1] === 'modules' || parts[1] === 'components') return parts.length > 4 ? 3 : null

  return null
}

/** The direct source files and subfolders of every folder under src/, at one revision. */
function foldersAt(rev) {
  const folders = new Map()
  const entry = (folder) => folders.get(folder) ?? folders.set(folder, { files: new Set(), subfolders: new Set() }).get(folder)

  for (const path of listFiles(rev, ['src']).filter(isSource)) {
    const parts = path.split('/')

    entry(folderOf(path)).files.add(path)

    for (let depth = 1; depth < parts.length - 1; depth += 1) {
      entry(parts.slice(0, depth).join('/')).subfolders.add(parts.slice(0, depth + 1).join('/'))
    }
  }

  return folders
}

const layerProblem = (path) => {
  if (path.split('/').length === 2) return path === ENTRY ? null : 'a source file at the root of src/: it belongs to one of the layers'

  return LAYERS.has(layerOf(path))
    ? null
    : `src/${layerOf(path)}/ is not a layer (${[...LAYERS].join(', ')}); adding one is the owner's decision`
}

function placementProblem(path) {
  if (layerOf(path) === 'pages' && !path.endsWith('.page.tsx'))
    return 'pages/ holds route modules only (*.page.tsx); the page composes a feature'
  if (layerOf(path) === 'lib' && path.endsWith('.tsx'))
    return 'lib/ is plain TypeScript; a component belongs in components/, a module or a feature'

  return null
}

function bucketProblem(path) {
  const bucket = path
    .split('/')
    .slice(1, -1)
    .find((segment) => BUCKETS.has(segment))

  return bucket === undefined ? null : `${bucket}/ names no subject; name the folder after what its files are about`
}

function sizeProblem(path, head) {
  if (isEntry(path) || UNSIZED.has(folderOf(path))) return null

  const files = [...(head.get(folderOf(path))?.files ?? [])].filter((file) => !isEntry(file))

  return files.length > MAX_FILES
    ? `${folderOf(path)}/ holds ${String(files.length)} source files, limit ${String(MAX_FILES)}: group them into subject folders`
    : null
}

/** A15, both ways: a file added beside subfolders, or a subfolder the change created beside files. */
function mixingProblem(path, head, base) {
  const folder = folderOf(path)

  if (!isEntry(path) && folder.includes('/') && (head.get(folder)?.subfolders.size ?? 0) > 0) {
    return `${folder}/ has subfolders, so its files belong in them; only index.ts sits beside subfolders`
  }

  const parts = path.split('/')

  for (let depth = 2; depth < parts.length - 1; depth += 1) {
    const parent = parts.slice(0, depth).join('/')
    const created = parts.slice(0, depth + 1).join('/')
    const beside = [...(head.get(parent)?.files ?? [])].filter((file) => !isEntry(file))

    if (!base.has(created) && beside.length > 0)
      return `${created}/ is a new folder beside the files of ${parent}/; move them into subfolders too`
  }

  return null
}

/** A4: an index.ts sits only at the root of a feature or a module. ast-grep's globs cannot anchor that depth. */
function nestedEntryProblem(path) {
  const parts = path.split('/')
  const start = UNIT_FILES[parts[1]]

  return start !== undefined && isEntry(path) && parts.length > start + 1
    ? `${folderOf(path)}/ holds an index.ts: only the root of a feature or a module has one`
    : null
}

/** A17: inside a feature or a module, a file sits in a kind folder, so its path says what it is. */
function kindFolderProblem(path) {
  const parts = path.split('/')
  const start = UNIT_FILES[parts[1]]

  if (start === undefined || parts.length <= start) return null
  if (parts.length === start + 1) {
    return isEntry(path)
      ? null
      : `${folderOf(path)}/ holds its index.ts and folders only: this file belongs in a kind folder (${[...KINDS].join(', ')})`
  }

  // A deeper index.ts is A4's to report.
  if (isEntry(path)) return null

  const folder = parts[parts.length - 2]

  return KINDS.has(folder)
    ? null
    : `${folder}/ is not a kind folder: a file of a feature or a module sits in one of ${[...KINDS].join(', ')}`
}

/** A17: the folders of a path, as the kinds a unit may hold, one name per kind, kinds as leaves, levels kept whole. */
function grammarProblem(path, head, base) {
  const parts = path.split('/')
  const folders = parts.slice(0, -1)

  if (layerOf(path) !== 'lib') {
    const synonym = folders.slice(2).find((segment) => segment in SYNONYMS)

    if (synonym !== undefined) return `${synonym}/ is a ${SYNONYMS[synonym]}/ folder: each kind of folder has one name`
  }

  const start = unitStart(parts)

  if (start === null) return kindFolderProblem(path)

  const inner = folders.slice(start)
  const nested = inner.findIndex((segment) => KINDS.has(segment))

  if (nested !== -1 && nested < inner.length - 1)
    return `${inner[nested]}/ holds files only; a subject goes above it, as <subject>/${inner[nested]}/`

  for (let depth = start; depth < folders.length; depth += 1) {
    const parent = folders.slice(0, depth).join('/')
    const created = folders.slice(0, depth + 1).join('/')
    const children = [...(head.get(parent)?.subfolders ?? [])].map((folder) => folder.slice(parent.length + 1))
    const kinds = children.filter((child) => KINDS.has(child))

    if (!base.has(created) && kinds.length > 0 && kinds.length < children.length) {
      return `${parent}/ mixes kinds (${kinds.join(', ')}) and subjects (${children.filter((child) => !KINDS.has(child)).join(', ')}): a level holds one or the other`
    }
  }

  return kindFolderProblem(path)
}

const args = parseArgs(process.argv.slice(2))
const head = foldersAt(args.head)
const base = foldersAt(args.base)
const added = changeSet({ ...args, paths: ['src'] })
  .filter((file) => ['A', 'R', 'C'].includes(file.status) && isSource(file.path))
  .map((file) => file.path)
  .filter((path) => !UNSHAPED_LAYERS.has(layerOf(path)))

const checks = [
  ['A4', nestedEntryProblem],
  ['A11', layerProblem],
  ['A12', placementProblem],
  ['N7', bucketProblem],
  ['A14', (path) => sizeProblem(path, head)],
  ['A15', (path) => mixingProblem(path, head, base)],
  ['A17', (path) => grammarProblem(path, head, base)],
]

const failures = added.flatMap((path) =>
  checks.map(([rule, check]) => ({ rule, file: path, message: check(path) })).filter(({ message }) => message !== null),
)

report({ failures }, args)
