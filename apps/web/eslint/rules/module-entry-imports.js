// modules-imported-by-their-entry: a module with an entry point (index-location) is imported from outside only through
// its `index.ts`, by its `@/` alias, and its own files reach each other by relative imports. The modules are every
// feature root, every root under src/modules, and the shared modules the caller lists.
import { importVisitors, resolveSpecifier, webPathOf } from './web-paths.js'

const UNIT_ROOT = /^src\/(?:features\/[^/]+\/[^/]+|modules\/[^/]+)/

function moduleOf(file, sharedModules) {
  const unit = UNIT_ROOT.exec(file)

  if (unit) return unit[0]

  return sharedModules.find((root) => file === root || file.startsWith(`${root}/`)) ?? null
}

const isEntry = (target, root) => target === root || /^\/index(\.tsx?)?$/.test(target.slice(root.length))

export const moduleEntryImports = {
  meta: {
    type: 'problem',
    schema: [
      {
        type: 'object',
        properties: { sharedModules: { type: 'array', items: { type: 'string' } } },
        additionalProperties: false,
      },
    ],
    messages: {
      entry: "Import {{ module }} through its entry point '{{ module }}/index.ts', not a file inside it.",
      relative: 'A file inside {{ module }} imports its own module through the @/ alias; use a relative path.',
      alias: 'A file outside {{ module }} imports it by a relative path; use its @/ alias.',
    },
  },
  create(context) {
    const sharedModules = context.options[0]?.sharedModules ?? []
    const importer = webPathOf(context.filename)

    if (importer === null) return {}

    const home = moduleOf(importer, sharedModules)

    return importVisitors((source) => {
      const resolved = resolveSpecifier(source.value, importer)
      const target = resolved && moduleOf(resolved.target, sharedModules)

      if (!target) return
      if (target === home) {
        if (resolved.aliased) context.report({ node: source, messageId: 'relative', data: { module: target } })

        return
      }

      if (!isEntry(resolved.target, target)) context.report({ node: source, messageId: 'entry', data: { module: target } })
      else if (!resolved.aliased) context.report({ node: source, messageId: 'alias', data: { module: target } })
    })
  },
}
