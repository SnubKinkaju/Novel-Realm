/**
 * The project a check runs in, as the unit of work found it, for a check that must tell a failure the unit added from
 * one that was already there. The folder the check runs in is taken out of the base tree into the folder of the unit,
 * with what git does not hold and its commands need linked in from the working tree (`LINKED`), once per base tree;
 * what a check gave there is kept too, so that the next run of the same unit reads it instead of running on the base
 * again.
 */
import { execFileSync } from 'node:child_process'
import { existsSync, mkdirSync, readFileSync, readdirSync, renameSync, rmSync, symlinkSync, writeFileSync } from 'node:fs'
import { dirname, join, relative } from 'node:path'
import { addedFailureLines } from './failure-lines.mjs'
import { git } from './unit.mjs'

// What a project needs that git does not hold: installed packages, and the Android SDK path of this machine.
const LINKED = ['node_modules', 'local.properties']
// What a project's commands read outside its folder: the web client generates its API types from the contract.
const ALSO = { 'apps/web': ['apps/api/openapi.json'] }
const MAX_ARCHIVE = 1024 * 1024 * 1024

function extract(unit, root) {
  const project = relative(unit.top, process.cwd())
  const paths = git(unit, ['ls-tree', '--name-only', unit.base, '--', project || '.', ...(ALSO[project] ?? [])])
    .split('\n')
    .filter(Boolean)

  mkdirSync(root, { recursive: true })

  if (paths.length > 0) {
    const archive = execFileSync('git', ['-C', unit.top, 'archive', '--format=tar', unit.base, '--', ...paths], {
      env: unit.env,
      maxBuffer: MAX_ARCHIVE,
    })

    execFileSync('tar', ['-x', '-C', root], { input: archive })
  }

  if (!existsSync(join(root, project))) return

  for (const name of LINKED) {
    const own = join(unit.top, project, name)
    const link = join(root, project, name)

    if (existsSync(own) && !existsSync(link)) symlinkSync(own, link)
  }
}

/** The folder of the base that stands for the one the check runs in; null when the base does not hold it. */
export function baseFolder(unit) {
  const trees = join(unit.dir, 'trees')
  // One extraction per project of the base: two checks that run in two projects each find their own.
  const project = relative(unit.top, process.cwd())
  const root = join(trees, `${unit.base}-${project.replaceAll('/', '_') || 'root'}`)

  if (!existsSync(root)) {
    // Weaver runs several checks of a unit at once: each extracts into a folder of its own, and the first one done gives
    // it its name. Only the tree of this base is kept.
    const own = `${root}.${String(process.pid)}`

    mkdirSync(trees, { recursive: true })
    for (const name of readdirSync(trees)) if (!name.startsWith(unit.base)) rmSync(join(trees, name), { recursive: true, force: true })
    extract(unit, own)

    try {
      renameSync(own, root)
    } catch (error) {
      rmSync(own, { recursive: true, force: true })
      if (!existsSync(root)) throw error
    }
  }

  const folder = join(root, project)

  return existsSync(folder) ? folder : null
}

// A result that was not written to its end, by a check stopped while it wrote, is no result.
function read(kept) {
  try {
    return JSON.parse(readFileSync(kept, 'utf8'))
  } catch {
    return undefined
  }
}

/**
 * What `run(dir)` gives in the base folder, `{ code, output }`, with that folder as `dir`; kept under `name` for this
 * base tree. null when the base does not hold the folder.
 */
export async function onBase(unit, name, run) {
  const kept = join(unit.dir, 'base-results', unit.base, `${name}.json`)
  const known = read(kept)

  if (known !== undefined) return known

  const dir = baseFolder(unit)

  if (dir === null) return null

  const result = { ...(await run(dir)), dir }

  mkdirSync(dirname(kept), { recursive: true })
  writeFileSync(kept, JSON.stringify(result))

  return result
}

/**
 * The verdict of a check that judges the whole project, `{ pass, output }`. `run(dir, base)` gives `{ code, output }`
 * for the folder it is given, the one the check runs in first. When it fails there, it runs on the base, and only the
 * lines the unit added to what the base printed fail the check.
 */
export async function onlyAdded(unit, name, run) {
  const end = await run(process.cwd(), false)

  if (end.code === 0) return { pass: true, output: end.output }

  const base = await onBase(unit, name, (dir) => run(dir, true))

  if (base === null || base.code === 0) return { pass: false, output: end.output }

  const added = addedFailureLines(end.output, base.output, process.cwd(), base.dir)

  return added.length === 0
    ? { pass: true, output: 'pass: the failure was already there before the unit of work' }
    : { pass: false, output: `Already failing before the unit of work. The lines the unit added:\n${added.join('\n')}` }
}
