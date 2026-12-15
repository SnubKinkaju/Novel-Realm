/**
 * Checks a theme or site file against the JSON schemas of schema/, with Node alone, so that a value the app cannot
 * read never reaches the index: the keywords those schemas use (type, const, enum, required, properties,
 * additionalProperties, items, $ref, anyOf, oneOf, minimum, exclusiveMinimum, minLength, pattern and the uri format),
 * and every `zone`, which must be one java.time knows. In a site file, a value set to null under the keys of
 * `nullable` is valid: it puts back the default of the theme.
 */
import { readFileSync } from 'node:fs'
import { join } from 'node:path'

/** A zone written as an offset, which java.time reads without the database of the zones: Z, +05:30, UTC+1, GMT-03. */
const OFFSET_ZONE = /^(?:Z|(?:UTC|GMT|UT)?[+-]\d{1,2}(?::?\d{2}(?::?\d{2})?)?|UTC|GMT|UT)$/

/** The schemas of a folder, read once each, by their file name. */
function schemaReader(folder) {
  const schemas = new Map()

  return (name) => {
    if (!schemas.has(name)) schemas.set(name, JSON.parse(readFileSync(join(folder, 'schema', name), 'utf8')))

    return schemas.get(name)
  }
}

/** The schema [ref] names, from the schema file [document], and the file it is in. */
function resolved(read, document, ref) {
  const [file, pointer = ''] = ref.split('#')
  const name = file === '' ? document : file
  const parts = pointer.split('/').filter((part) => part !== '')
  const schema = parts.reduce((node, part) => node?.[part.replaceAll('~1', '/').replaceAll('~0', '~')], read(name))

  if (schema === undefined) throw new Error(`${document}: no schema at ${ref}`)

  return { schema, document: name }
}

function typeOf(value) {
  if (value === null) return 'null'

  if (Array.isArray(value)) return 'array'

  return Number.isInteger(value) ? 'integer' : typeof value
}

function hasType(value, type) {
  const actual = typeOf(value)

  return [type].flat().some((expected) => expected === actual || (expected === 'number' && actual === 'integer'))
}

const same = (left, right) => JSON.stringify(left) === JSON.stringify(right)

function isUri(value) {
  try {
    return new URL(value).protocol !== ''
  } catch {
    return false
  }
}

function isZone(zone) {
  if (OFFSET_ZONE.test(zone)) return true

  try {
    new Intl.DateTimeFormat('en', { timeZone: zone })

    return true
  } catch {
    return false
  }
}

/** Where [at] is in the file, for a problem: its path of keys, or the file itself. */
const placeOf = (at) => (at === '' ? 'the file' : at)

/** The problems of [value] against [schema], at [at] of the file, [context] holding the reader and the document. */
function check(value, schema, context, at) {
  if (schema === true || schema === undefined || (value === null && context.nullable)) return []

  if (schema === false) return [`${placeOf(at)}: is not allowed here`]

  const problems = []

  if (schema.$ref !== undefined) {
    const target = resolved(context.read, context.document, schema.$ref)

    problems.push(...check(value, target.schema, { ...context, document: target.document }, at))
  }

  if (schema.type !== undefined && !hasType(value, schema.type)) {
    return [...problems, `${placeOf(at)}: must be ${[schema.type].flat().join(' or ')}`]
  }

  problems.push(...checkValue(value, schema, at), ...checkChildren(value, schema, context, at))
  problems.push(...checkAlternatives(value, schema, context, at))

  return problems
}

function checkValue(value, schema, at) {
  const problems = []

  if ('const' in schema && !same(value, schema.const)) problems.push(`${at}: must be ${JSON.stringify(schema.const)}`)

  if (schema.enum !== undefined && !schema.enum.some((option) => same(option, value))) {
    problems.push(`${at}: must be one of ${schema.enum.map((option) => JSON.stringify(option)).join(', ')}`)
  }

  if (typeof value === 'number' && schema.minimum !== undefined && value < schema.minimum) {
    problems.push(`${at}: must be at least ${schema.minimum}`)
  }

  if (typeof value === 'number' && schema.exclusiveMinimum !== undefined && value <= schema.exclusiveMinimum) {
    problems.push(`${at}: must be above ${schema.exclusiveMinimum}`)
  }

  if (typeof value === 'string') problems.push(...checkString(value, schema, at))

  return problems
}

function checkString(value, schema, at) {
  const problems = []

  if (schema.minLength !== undefined && value.length < schema.minLength) problems.push(`${at}: is too short`)

  if (schema.pattern !== undefined && !new RegExp(schema.pattern, 'u').test(value)) {
    problems.push(`${at}: must match ${schema.pattern}`)
  }

  if (schema.format === 'uri' && !isUri(value)) problems.push(`${at}: must be an address`)

  if (at.endsWith('.zone') && !isZone(value)) problems.push(`${at}: ${value} is no zone of java.time`)

  return problems
}

function checkChildren(value, schema, context, at) {
  if (Array.isArray(value)) {
    if (schema.items === undefined) return []

    return value.flatMap((item, index) => check(item, schema.items, context, `${at}[${index}]`))
  }

  if (typeOf(value) !== 'object') return []

  const missing = (schema.required ?? []).filter((key) => !(key in value)).map((key) => `${placeOf(at)}: lacks ${key}`)
  const children = Object.entries(value).flatMap(([key, child]) => {
    const known = schema.properties?.[key]
    const childSchema = known ?? schema.additionalProperties
    const nullable = context.nullable || (at === '' && context.nullableKeys.includes(key))

    return check(child, childSchema, { ...context, nullable }, at === '' ? key : `${at}.${key}`)
  })

  return [...missing, ...children]
}

function checkAlternatives(value, schema, context, at) {
  const passing = (alternatives) =>
    alternatives.filter((alternative) => check(value, alternative, context, at).length === 0).length

  if (schema.anyOf !== undefined && passing(schema.anyOf) === 0) return [`${placeOf(at)}: matches none of its shapes`]

  if (schema.oneOf !== undefined && passing(schema.oneOf) !== 1) {
    return [`${placeOf(at)}: must match exactly one of its shapes`]
  }

  return []
}

/**
 * The problems of [file], read from [path], against the schema [schemaName] of schema/ in [folder]; a null under one
 * of [nullable], the keys of a site file that change its theme, puts back the default of the theme.
 */
export function schemaProblems(folder, schemaName, file, path, nullable = []) {
  const context = { read: schemaReader(folder), document: schemaName, nullable: false, nullableKeys: nullable }

  return check(file, { $ref: `${schemaName}#` }, context, '').map((problem) => `${path}: ${problem}`)
}
