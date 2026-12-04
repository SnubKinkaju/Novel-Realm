// Paths relative to the root of the web client, shared by the import rules.
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const WEB_ROOT = fileURLToPath(new URL('../..', import.meta.url))

/** The linted file relative to the web client, or null when it lies outside. */
export function webPathOf(filename) {
  const relative = path.relative(WEB_ROOT, filename).split(path.sep).join('/')

  return relative.startsWith('..') ? null : relative
}

/** An import specifier resolved to a path of the web client without extension: `@/x` or a relative path; null for a package. */
export function resolveSpecifier(specifier, importer) {
  if (specifier.startsWith('@/')) return { target: `src/${specifier.slice(2)}`, aliased: true }
  if (!specifier.startsWith('.')) return null

  return { target: path.posix.join(path.posix.dirname(importer), specifier), aliased: false }
}

/** The visitors of every place a module names another: static imports, re-exports and dynamic imports. */
export function importVisitors(check) {
  const visit = (node) => {
    if (node.source?.type === 'Literal' && typeof node.source.value === 'string') check(node.source)
  }

  return { ImportDeclaration: visit, ExportNamedDeclaration: visit, ExportAllDeclaration: visit, ImportExpression: visit }
}
