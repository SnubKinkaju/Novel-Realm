// Builds the emoji data of the app and of the API from Unicode's emoji-test.txt and the CLDR annotations.
//
// The app gets apps/mobile/app/src/main/assets/emoji/emoji.tsv, one line per base emoji in CLDR order:
//   emoji <TAB> group <TAB> skin tone variants <TAB> French name|French keywords <TAB> English name
// The API gets apps/api/src/main/resources/emoji/rgi-emoji.txt, every fully-qualified sequence as hex code points.
// With --sql-pairs, it prints the (unqualified, fully-qualified) pairs as a SQL VALUES list instead.
import { mkdir, writeFile } from 'node:fs/promises'
import { dirname, join } from 'node:path'
import { parseArgs } from 'node:util'

const CLDR = 'https://raw.githubusercontent.com/unicode-org/cldr/main/common'
const VARIATION_SELECTOR = '\u{FE0F}'
const FACING_RIGHT = '\u{200D}\u{27A1}\u{FE0F}'
const SKIN_TONES = /[\u{1F3FB}-\u{1F3FF}]/gu
const HAS_SKIN_TONE = /[\u{1F3FB}-\u{1F3FF}]/u
const GROUPS = new Map([
  ['Smileys & Emotion', 'smileys'],
  ['People & Body', 'people'],
  ['Animals & Nature', 'nature'],
  ['Food & Drink', 'food'],
  ['Travel & Places', 'travel'],
  ['Activities', 'activities'],
  ['Objects', 'objects'],
  ['Symbols', 'symbols'],
  ['Flags', 'flags'],
])

const { values } = parseArgs({
  options: {
    version: { type: 'string', default: '16.0' },
    root: { type: 'string', default: process.cwd() },
    'sql-pairs': { type: 'boolean', default: false },
  },
})

async function download(url) {
  const response = await fetch(url)

  if (!response.ok) throw new Error(`${url} answered ${response.status}`)

  return response.text()
}

function emojiTestUrl(version) {
  const major = Number.parseInt(version, 10)

  return major >= 17
    ? `https://www.unicode.org/Public/${version}.0/emoji/emoji-test.txt`
    : `https://unicode.org/Public/emoji/${version}/emoji-test.txt`
}

function parseEmojiTest(text) {
  const rows = []
  let group = null

  for (const line of text.split('\n')) {
    if (line.startsWith('# group:')) group = line.slice('# group:'.length).trim()
    if (!line.trim() || line.startsWith('#')) continue

    const match = /^([0-9A-F ]+?)\s*;\s*(\S+)\s*#\s*\S+\s+E\S+\s+(.*)$/u.exec(line)
    if (!match) continue

    const emoji = String.fromCodePoint(...match[1].split(' ').map((hex) => Number.parseInt(hex, 16)))
    rows.push({ emoji, status: match[2], group, englishName: match[3].trim() })
  }

  return rows
}

function parseAnnotations(xml) {
  const names = new Map()
  const keywords = new Map()
  const pattern = /<annotation cp="([^"]+)"( type="tts")?>([^<]*)<\/annotation>/gu

  for (const [, cp, tts, body] of xml.matchAll(pattern)) {
    const text = decodeEntities(body).trim()
    if (tts) names.set(cp, text)
    else keywords.set(cp, text.split('|').map((word) => word.trim()).filter(Boolean))
  }

  return { names, keywords }
}

function decodeEntities(text) {
  return text.replaceAll('&amp;', '&').replaceAll('&quot;', '"').replaceAll('&apos;', "'")
    .replaceAll('&lt;', '<').replaceAll('&gt;', '>')
}

const unqualifiedKey = (emoji) => emoji.replaceAll(VARIATION_SELECTOR, '')

function isUniformTone(emoji) {
  return new Set(emoji.match(SKIN_TONES) ?? []).size === 1
}

function buildEntries(rows, french, english) {
  const qualified = rows.filter((row) => row.status === 'fully-qualified' && GROUPS.has(row.group))
  const byKey = new Map(qualified.map((row) => [unqualifiedKey(row.emoji), row]))
  const entries = new Map()

  for (const row of qualified) {
    if (row.emoji.includes(FACING_RIGHT)) continue
    if (HAS_SKIN_TONE.test(row.emoji)) {
      const base = byKey.get(unqualifiedKey(row.emoji.replace(SKIN_TONES, '')))
      if (base && isUniformTone(row.emoji)) entries.get(base.emoji)?.variants.push(row.emoji)
      continue
    }

    const key = unqualifiedKey(row.emoji)
    const name = french.names.get(key) ?? row.englishName
    const words = (french.keywords.get(key) ?? []).filter((word) => word !== name)
    entries.set(row.emoji, {
      emoji: row.emoji, group: GROUPS.get(row.group), variants: [],
      label: [name, ...words].join('|'), englishName: english.names.get(key) ?? row.englishName,
    })
  }

  return [...entries.values()]
}

function mergeAnnotations(...sources) {
  const merged = { names: new Map(), keywords: new Map() }

  for (const source of sources) {
    for (const [key, value] of source.names) if (!merged.names.has(key)) merged.names.set(key, value)
    for (const [key, value] of source.keywords) if (!merged.keywords.has(key)) merged.keywords.set(key, value)
  }

  return merged
}

const hex = (emoji) => [...emoji].map((char) => char.codePointAt(0).toString(16).toUpperCase()).join(' ')

const sqlString = (text) => `'${text.replaceAll("'", "''")}'`

async function writeOutput(path, content) {
  await mkdir(dirname(path), { recursive: true })
  await writeFile(path, content)
}

async function main() {
  const rows = parseEmojiTest(await download(emojiTestUrl(values.version)))

  if (values['sql-pairs']) {
    const fully = new Map(rows.filter((row) => row.status === 'fully-qualified')
      .map((row) => [unqualifiedKey(row.emoji), row.emoji]))
    const pairs = rows.filter((row) => row.status !== 'fully-qualified' && row.status !== 'component')
      .map((row) => [row.emoji, fully.get(unqualifiedKey(row.emoji))]).filter(([, target]) => target)
    process.stdout.write(`${pairs.map(([raw, target]) => `(${sqlString(raw)}, ${sqlString(target)})`).join(',\n')}\n`)
    return
  }

  const [fr, frDerived, en, enDerived] = await Promise.all([
    'annotations/fr.xml', 'annotationsDerived/fr.xml', 'annotations/en.xml', 'annotationsDerived/en.xml',
  ].map(async (path) => parseAnnotations(await download(`${CLDR}/${path}`))))
  const entries = buildEntries(rows, mergeAnnotations(fr, frDerived), mergeAnnotations(en, enDerived))
  const tsv = entries.map((entry) => [entry.emoji, entry.group, entry.variants.join(' '), entry.label,
    entry.englishName].join('\t'))
  const rgi = rows.filter((row) => row.status === 'fully-qualified' && GROUPS.has(row.group))
    .map((row) => hex(row.emoji))

  await writeOutput(join(values.root, 'apps/mobile/app/src/main/assets/emoji/emoji.tsv'), `${tsv.join('\n')}\n`)
  await writeOutput(join(values.root, 'apps/api/src/main/resources/emoji/rgi-emoji.txt'), `${rgi.join('\n')}\n`)
  process.stdout.write(`${entries.length} base emoji for the app, ${rgi.length} sequences for the API\n`)
}

await main()
