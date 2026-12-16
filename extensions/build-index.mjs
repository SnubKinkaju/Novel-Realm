#!/usr/bin/env node
/**
 * Writes index.json from the theme and site files of this folder, with Node alone:
 *
 *   node build-index.mjs           rewrites index.json
 *   node build-index.mjs --check   fails, writing nothing, when index.json is not what this script would write
 *
 * Each file is checked against its JSON schema of schema/ first. Each entry carries the revision of its file and the
 * sha256 of its bytes, and a site entry the logo its file names, of icons/, with the sha256 of the logo. A file whose
 * bytes changed while its revision did not is refused: the app downloads a file again only when its revision moves. The
 * revision of the index itself moves whenever an entry does; userAgentChromeFloor is kept as written by hand.
 */
import { createHash } from 'node:crypto'
import { existsSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs'
import { dirname, join, relative, sep } from 'node:path'
import { fileURLToPath } from 'node:url'
import { schemaProblems } from './validate-schema.mjs'

const FOLDER = dirname(fileURLToPath(import.meta.url))
const INDEX = join(FOLDER, 'index.json')
const SCHEMA = 1
// The engine that reads this shape of index: an app refuses an index that asks for a newer one.
const INDEX_MIN_APP_ENGINE = 1
const FIRST_CHROME_FLOOR = 149
const KEY = /^[a-z0-9-]+$/
const KOTLIN = /^[A-Z][A-Za-z0-9]*$/
// The side of a logo, in pixels: the app scales it down to the 40 or 48 dp it draws.
const ICON_SIDE = 192
const ICON_FILE = /\.(png|webp)$/
// The keys of a site file that change its theme, where a null puts back the default of the theme.
const SITE_CHANGES = ['overrides', 'vocabulary', 'filters']

const problems = []

/** The files under a folder of this one whose name [matches], as paths relative to it with forward slashes, sorted. */
function filesOf(folder, matches = (name) => name.endsWith('.json')) {
  const root = join(FOLDER, folder)

  if (!existsSync(root)) return []

  const walk = (directory) =>
    readdirSync(directory).flatMap((name) => {
      const path = join(directory, name)

      return statSync(path).isDirectory() ? walk(path) : matches(name) ? [path] : []
    })

  return walk(root)
    .map((path) => relative(FOLDER, path).split(sep).join('/'))
    .sort()
}

function positiveInteger(file, path, field) {
  const value = file[field]

  if (!Number.isInteger(value) || value < 1) problems.push(`${path}: ${field} must be a positive integer`)

  return value
}

const sha256Of = (bytes) => createHash('sha256').update(bytes).digest('hex')

/** The width and height of a PNG or WebP image, or null for bytes of neither. */
function imageSize(bytes) {
  if (bytes.subarray(1, 4).toString('latin1') === 'PNG') return [bytes.readUInt32BE(16), bytes.readUInt32BE(20)]

  if (bytes.subarray(0, 4).toString('latin1') !== 'RIFF' || bytes.subarray(8, 12).toString('latin1') !== 'WEBP') {
    return null
  }

  const chunk = bytes.subarray(12, 16).toString('latin1')

  if (chunk === 'VP8L') {
    const bits = bytes.readUInt32LE(21)

    return [(bits & 0x3fff) + 1, ((bits >> 14) & 0x3fff) + 1]
  }

  if (chunk === 'VP8X') return [bytes.readUIntLE(24, 3) + 1, bytes.readUIntLE(27, 3) + 1]

  return chunk === 'VP8 ' ? [bytes.readUInt16LE(26) & 0x3fff, bytes.readUInt16LE(28) & 0x3fff] : null
}

/** The logo a site file names, with the sha256 of its bytes, once it is a square PNG or WebP of ICON_SIDE pixels. */
function iconOf(path, icon) {
  if (icon === undefined) return undefined

  if (!existsSync(join(FOLDER, icon))) {
    problems.push(`${path}: no logo ${icon}`)

    return undefined
  }

  const bytes = readFileSync(join(FOLDER, icon))
  const size = imageSize(bytes)

  if (size === null || size[0] !== ICON_SIDE || size[1] !== ICON_SIDE) {
    problems.push(`${icon}: a logo is a PNG or WebP of ${ICON_SIDE} by ${ICON_SIDE} pixels`)
  }

  return { path: icon, sha256: sha256Of(bytes) }
}

/** The entry of one file, checked against what its folder and its name say it is. */
function entryOf(path) {
  const bytes = readFileSync(join(FOLDER, path))
  let file

  try {
    file = JSON.parse(bytes.toString('utf8'))
  } catch (error) {
    problems.push(`${path}: not JSON (${error.message})`)

    return null
  }

  if (file.schema !== SCHEMA) problems.push(`${path}: schema must be ${SCHEMA}`)

  // A value the app cannot read, such as an unknown zone or a rate limit of no request, would leave its site without
  // a source: the schemas refuse it here, before the index names the file.
  if (path.startsWith('themes/')) problems.push(...schemaProblems(FOLDER, 'theme.schema.json', file, path))
  else problems.push(...schemaProblems(FOLDER, 'site.schema.json', file, path, SITE_CHANGES))

  if (typeof file.key !== 'string' || !KEY.test(file.key)) problems.push(`${path}: key must match ${KEY}`)

  const entry = {
    key: file.key,
    path,
    revision: positiveInteger(file, path, 'revision'),
    minAppEngine: positiveInteger(file, path, 'minAppEngine'),
    sha256: sha256Of(bytes),
  }

  if (path.startsWith('themes/')) {
    if (path !== `themes/${file.key}.json`) problems.push(`${path}: a theme file is named themes/<key>.json`)

    return entry
  }

  if (path !== `sites/${file.language}/${file.key}.json`) problems.push(`${path}: a site file is named sites/<language>/<key>.json`)

  if (file.theme === undefined && file.kotlin === undefined) problems.push(`${path}: a site names a theme, a kotlin class or both`)

  if (file.kotlin !== undefined && !KOTLIN.test(file.kotlin)) problems.push(`${path}: kotlin must match ${KOTLIN}`)

  if (typeof file.baseUrl !== 'string' || !/^https:\/\/[^/]+$/.test(file.baseUrl)) problems.push(`${path}: baseUrl must be https://<host>`)

  const icon = iconOf(path, file.icon)

  return { ...entry, name: file.name, language: file.language, theme: file.theme, kotlin: file.kotlin, identity: file.identity, icon }
}

function checkedEntries(folder, previous) {
  const entries = filesOf(folder).map(entryOf).filter((entry) => entry !== null)
  const before = new Map((previous ?? []).map((entry) => [entry.key, entry]))
  const keys = new Set()

  for (const entry of entries) {
    if (keys.has(entry.key)) problems.push(`${entry.path}: the key ${entry.key} is used twice in ${folder}/`)

    keys.add(entry.key)

    const old = before.get(entry.key)

    if (old !== undefined && old.sha256 !== entry.sha256 && entry.revision <= old.revision) {
      problems.push(`${entry.path}: its content changed, so its revision must rise above ${old.revision}`)
    }
  }

  return entries
}

const previous = existsSync(INDEX) ? JSON.parse(readFileSync(INDEX, 'utf8')) : null
const themes = checkedEntries('themes', previous?.themes)
const sites = checkedEntries('sites', previous?.sites)
const themeKeys = new Set(themes.map((theme) => theme.key))

for (const site of sites.filter((entry) => entry.theme !== undefined && !themeKeys.has(entry.theme))) {
  problems.push(`${site.path}: no theme file themes/${site.theme}.json`)
}

// A variant names the site of its family, which is its own family: the server and the sync keep a novel under that key.
const siteKeys = new Map(sites.map((site) => [site.key, site]))

for (const site of sites.filter((entry) => entry.identity !== undefined)) {
  const family = siteKeys.get(site.identity)

  if (family === undefined || family.identity !== undefined || site.identity === site.key) {
    problems.push(`${site.path}: identity ${site.identity} must be the key of another site that has no identity`)
  }
}

// A logo no site names would ship in the APK for nothing.
const named = new Set(sites.map((site) => site.icon?.path))

for (const icon of filesOf('icons', () => true).filter((path) => !named.has(path))) {
  problems.push(ICON_FILE.test(icon) ? `${icon}: no site names this logo` : `${icon}: a logo is a .png or .webp file`)
}

if (problems.length > 0) {
  console.error(problems.join('\n'))
  process.exit(1)
}

const changed = JSON.stringify([previous?.themes, previous?.sites]) !== JSON.stringify([themes, sites])
const index = {
  schema: SCHEMA,
  revision: previous === null ? 1 : previous.revision + (changed ? 1 : 0),
  minAppEngine: INDEX_MIN_APP_ENGINE,
  userAgentChromeFloor: previous?.userAgentChromeFloor ?? FIRST_CHROME_FLOOR,
  themes,
  sites,
}
const written = `${JSON.stringify(index, null, 2)}\n`
const indexProblems = schemaProblems(FOLDER, 'index.schema.json', JSON.parse(written), 'index.json')

if (indexProblems.length > 0) {
  console.error(indexProblems.join('\n'))
  process.exit(1)
}

if (process.argv.includes('--check')) {
  if (previous === null || readFileSync(INDEX, 'utf8') !== written) {
    console.error('index.json is out of date: run node build-index.mjs')
    process.exit(1)
  }

  console.log('index.json is up to date')
} else {
  writeFileSync(INDEX, written)
  console.log(`index.json written, revision ${index.revision}: ${themes.length} themes, ${sites.length} sites`)
}
