#!/usr/bin/env node
/**
 * `apps/api/openapi.json` -> `src/lib/api/schema.d.ts`. The API writes the document and its gate test keeps it current;
 * this script only translates it.
 *
 * Usage: `npm run api:types`, `npm run api:check` (exits 1 when the types are stale).
 */
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import openapiTS, { astToString } from 'openapi-typescript'
import ts from 'typescript'

const WEB_ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const SOURCE = resolve(WEB_ROOT, '../api/openapi.json')
const TARGET = join(WEB_ROOT, 'src/lib/api/schema.d.ts')
const CHECK = process.argv.includes('--check')
// A multipart file part is a Blob in the browser, not the string the document's `format: binary` reads as.
const BLOB = ts.factory.createTypeReferenceNode(ts.factory.createIdentifier('Blob'))
const NULL = ts.factory.createLiteralTypeNode(ts.factory.createNull())

function readOrEmpty(path) {
  try {
    return readFileSync(path, 'utf8')
  } catch {
    return ''
  }
}

const document = JSON.parse(readFileSync(SOURCE, 'utf8'))
const schemas = document.components?.schemas ?? {}
const ast = await openapiTS(document, {
  defaultNonNullable: false,
  rootTypes: true,
  rootTypesNoSchemaPrefix: true,
  rootTypesKeepCasing: true,
  // A free-form object such as the account's `preferences` reads as Record<string, unknown>, not Record<string, never>.
  emptyObjectsUnknown: true,
  transform(schemaObject) {
    if (schemaObject.format !== 'binary') return undefined

    return schemaObject.nullable === true ? ts.factory.createUnionTypeNode([BLOB, NULL]) : BLOB
  },
})
const header = ['/**', ' * Generated from apps/api/openapi.json by scripts/generate-api-types.mjs: do not edit.', ' */', ''].join('\n')
const output = header + astToString(ast)

if (CHECK) {
  if (readOrEmpty(TARGET) !== output) {
    console.error('src/lib/api/schema.d.ts is stale: run `npm run api:types` and commit the result.')
    process.exit(1)
  }

  console.log('schema.d.ts is up to date')
} else {
  mkdirSync(dirname(TARGET), { recursive: true })
  writeFileSync(TARGET, output)
  console.log(`schema.d.ts: ${String(Object.keys(schemas).length)} schemas generated from apps/api/openapi.json`)
}
