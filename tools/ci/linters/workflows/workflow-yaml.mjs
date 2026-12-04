/**
 * A reader of the block YAML GitHub Actions files are written in, enough for the conventions of check-workflows.mjs:
 * block mappings and sequences, compact sequences under a key, plain and quoted scalars, block scalars (`|`, `>`) and
 * flow collections on one line. Every node keeps its line, and a scalar keeps its trailing comment, where a pinned
 * action carries its version. Anchors, aliases, tags and flow collections over several lines are read as text:
 * jactionlint is the judge of the syntax.
 *
 * A node is `{ kind: 'map', line, entries }` (entries: Map of key to `{ line, value }`), `{ kind: 'seq', line, items }`
 * or `{ kind: 'scalar', line, value, comment }`.
 */
const KEY = /^("(?:[^"\\]|\\.)*"|'(?:[^']|'')*'|[^\s#'"{}[\],&*!|>%@`-][^#'"]*?)\s*:(?=\s|$)/
const SEQUENCE_ITEM = /^-(?:\s|$)/
const BLOCK_SCALAR = /^[|>][-+0-9]*\s*(?:#.*)?$/
const IGNORED_LINE = /^(?:#|---\s*$|\.\.\.\s*$|%)/

class Lines {
  constructor(text) {
    this.raw = text.split('\n').map((line) => line.replace(/\r$/, ''))
    this.index = 0
    this.pending = null
  }

  /** The next line that holds YAML, or null at the end; `pending` replaces it by the rest of a `- key: value` item. */
  peek() {
    if (this.pending) return this.pending

    while (this.index < this.raw.length) {
      const raw = this.raw[this.index]
      const content = raw.trim()

      if (content === '' || IGNORED_LINE.test(content)) {
        this.index++
        continue
      }

      return { indent: raw.length - raw.trimStart().length, content, number: this.index + 1 }
    }

    return null
  }

  advance() {
    this.pending = null
    this.index++
  }
}

const unquote = (text) => {
  if (text.startsWith('"')) return text.slice(1, -1).replace(/\\(.)/g, '$1')
  if (text.startsWith("'")) return text.slice(1, -1).replace(/''/g, "'")

  return text
}

/** The index just after the bracket or quote that closes the one at `start`, or -1. */
function closingIndex(text, start) {
  const open = text[start]

  if (open === '"' || open === "'") {
    for (let index = start + 1; index < text.length; index++) {
      if (open === '"' && text[index] === '\\') index++
      else if (text[index] === open && !(open === "'" && text[index + 1] === "'")) return index + 1
      else if (open === "'" && text[index] === "'") index++
    }

    return -1
  }

  let depth = 0

  for (let index = start; index < text.length; index++) {
    const char = text[index]

    if (char === '"' || char === "'") {
      const end = closingIndex(text, index)

      if (end === -1) return -1
      index = end - 1
    } else if (char === '[' || char === '{') depth++
    else if (char === ']' || char === '}') {
      depth--
      if (depth === 0) return index + 1
    }
  }

  return -1
}

/** The top-level parts of the inside of a flow collection, split on its commas. */
function flowParts(inside) {
  const parts = []
  let start = 0

  for (let index = 0; index < inside.length; index++) {
    const char = inside[index]

    if (char === '"' || char === "'" || char === '[' || char === '{') {
      const end = closingIndex(inside, index)

      index = end === -1 ? inside.length : end - 1
    } else if (char === ',') {
      parts.push(inside.slice(start, index).trim())
      start = index + 1
    }
  }

  parts.push(inside.slice(start).trim())

  return parts.filter((part) => part !== '')
}

function flowNode(text, line) {
  const parts = flowParts(text.slice(1, -1))

  if (text.startsWith('[')) return { kind: 'seq', line, items: parts.map((part) => inlineNode(part, line).node) }

  const entries = new Map()

  for (const part of parts) {
    const key = KEY.exec(part)

    if (key) entries.set(unquote(key[1].trim()), { line, value: inlineNode(part.slice(key[0].length).trim(), line).node })
    else entries.set(unquote(part), { line, value: { kind: 'scalar', line, value: '', comment: null } })
  }

  return { kind: 'map', line, entries }
}

/** A value written on the line of its key or item: `{ node, open }`, open when a plain scalar may continue below. */
function inlineNode(text, line) {
  const first = text[0]

  if (first === '"' || first === "'" || first === '[' || first === '{') {
    const end = closingIndex(text, 0)

    if (end !== -1) {
      const after = text.slice(end).trim()
      const comment = after.startsWith('#') ? after.slice(1).trim() : null
      const quoted = text.slice(0, end)
      const node = first === '[' || first === '{' ? flowNode(quoted, line) : { kind: 'scalar', line, value: unquote(quoted), comment }

      return { node: { ...node, comment }, open: false }
    }
  }

  const hash = /(?:^|\s)#/.exec(text)
  const value = (hash ? text.slice(0, hash.index) : text).trimEnd()
  const comment = hash ? text.slice(hash.index).trim().slice(1).trim() : null

  return { node: { kind: 'scalar', line, value, comment }, open: comment === null }
}

class Reader {
  constructor(text) {
    this.lines = new Lines(text)
  }

  node(minIndent) {
    const line = this.lines.peek()

    if (!line || line.indent < minIndent) return null
    if (SEQUENCE_ITEM.test(line.content)) return this.sequence(line.indent)
    if (KEY.test(line.content)) return this.mapping(line.indent)

    this.lines.advance()

    return this.continued(inlineNode(line.content, line.number), line.indent - 1)
  }

  mapping(indent) {
    const first = this.lines.peek()
    const node = { kind: 'map', line: first.number, entries: new Map() }
    let line

    while ((line = this.lines.peek()) && line.indent === indent && !SEQUENCE_ITEM.test(line.content)) {
      const key = KEY.exec(line.content)

      if (!key) break

      this.lines.advance()
      node.entries.set(unquote(key[1].trim()), { line: line.number, value: this.value(line.content.slice(key[0].length).trim(), line, indent, true) })
    }

    return node
  }

  sequence(indent) {
    const first = this.lines.peek()
    const node = { kind: 'seq', line: first.number, items: [] }
    let line

    while ((line = this.lines.peek()) && line.indent === indent && SEQUENCE_ITEM.test(line.content)) {
      const rest = line.content.slice(1).trimStart()

      if (KEY.test(rest) || SEQUENCE_ITEM.test(rest)) {
        const inner = indent + line.content.length - rest.length

        this.lines.pending = { indent: inner, content: rest, number: line.number }
        node.items.push(this.node(inner))
      } else {
        this.lines.advance()
        node.items.push(this.value(rest, line, indent, false))
      }
    }

    return node
  }

  /** The value after `key:` or `-`, on its line or on the lines below, deeper than `indent`. */
  value(rest, line, indent, underKey) {
    if (rest === '' || rest.startsWith('#')) {
      const next = this.lines.peek()

      if (next && next.indent > indent) return this.node(next.indent)
      if (next && underKey && next.indent === indent && SEQUENCE_ITEM.test(next.content)) return this.sequence(indent)

      return { kind: 'scalar', line: line.number, value: '', comment: null }
    }

    if (BLOCK_SCALAR.test(rest)) return this.blockScalar(line, indent)

    return this.continued(inlineNode(rest, line.number), indent)
  }

  /** A plain scalar goes on over the lines deeper than its key. */
  continued({ node, open }, indent) {
    let next

    while (open && (next = this.lines.peek()) && next.indent > indent && !KEY.test(next.content)) {
      this.lines.advance()
      node.value = `${node.value} ${next.content}`
    }

    return node
  }

  blockScalar(line, indent) {
    const raw = this.lines.raw
    const body = []
    let index = this.lines.index

    while (index < raw.length && (raw[index].trim() === '' || raw[index].length - raw[index].trimStart().length > indent)) {
      body.push(raw[index])
      index++
    }

    while (body.length > 0 && body.at(-1).trim() === '') body.pop()

    const firstContent = body.findIndex((text) => text.trim() !== '')
    const margin = firstContent === -1 ? 0 : body[firstContent].length - body[firstContent].trimStart().length
    const startLine = this.lines.index + 1 + Math.max(firstContent, 0)

    this.lines.index += body.length

    return { kind: 'scalar', line: startLine, value: body.slice(Math.max(firstContent, 0)).map((text) => text.slice(margin)).join('\n'), comment: null, block: true }
  }
}

/** The root node of a YAML document, or null when it holds nothing. */
export function readYaml(text) {
  return new Reader(text).node(0)
}

/** The entry `{ line, value }` at the end of a path of keys through nested mappings, or null. */
export function entryAt(node, ...keys) {
  let entry = { line: node?.line, value: node }

  for (const key of keys) {
    if (entry.value?.kind !== 'map') return null
    entry = entry.value.entries.get(key) ?? null
    if (entry === null) return null
  }

  return entry
}

/** The value at a path of keys, or null. */
export const valueAt = (node, ...keys) => entryAt(node, ...keys)?.value ?? null

/** The text of a scalar, or null for another node. */
export const textOf = (node) => (node?.kind === 'scalar' ? node.value : null)
