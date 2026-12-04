// layers-hold-what-they-name: what a shared layer may hold, read from what it imports. Types cross every layer
// freely; values do not.
import { resolveSpecifier, webPathOf } from './web-paths.js'

const DATA_PACKAGES = new Set(['@tanstack/react-query'])
// The query definitions and the transport. Its error classes are not a read: a component may tell an error apart.
const DATA_TARGETS = /^src\/lib\/(?:queries|api)(?:\/|$)/
const DATA_EXEMPT = /^src\/lib\/api\/api\.error$/
const REACT_PACKAGES = /^react(-dom)?(\/|$)/

const typeOnly = (node) =>
  node.importKind === 'type' ||
  node.exportKind === 'type' ||
  (node.specifiers?.length > 0 && node.specifiers.every((specifier) => specifier.importKind === 'type' || specifier.exportKind === 'type'))

/**
 * components/ and hooks/ read no data: a piece that queries, or holds state several screens share, is a module or a
 * feature. lib/ is plain TypeScript: a component or a hook belongs to a layer that renders.
 */
export const layerContents = {
  meta: {
    type: 'problem',
    schema: [
      {
        type: 'object',
        properties: {
          presentation: { type: 'array', items: { type: 'string' } },
          pure: { type: 'array', items: { type: 'string' } },
        },
        additionalProperties: false,
      },
    ],
    messages: {
      data: '{{ layer }}/ reads no data ({{ source }}): a piece that queries or holds shared state is a module or a feature.',
      react:
        '{{ layer }}/ is plain TypeScript ({{ source }}): a component or a hook belongs in components/, hooks/, a module or a feature.',
    },
  },
  create(context) {
    const { presentation = [], pure = [] } = context.options[0] ?? {}
    const importer = webPathOf(context.filename)
    const layer = importer === null ? undefined : /^src\/([^/]+)\//.exec(importer)?.[1]

    if (layer === undefined || (!presentation.includes(layer) && !pure.includes(layer))) return {}

    const readsData = (specifier) => {
      const target = resolveSpecifier(specifier, importer)?.target ?? ''

      return DATA_PACKAGES.has(specifier) || (DATA_TARGETS.test(target) && !DATA_EXEMPT.test(target))
    }
    const visit = (node) => {
      const source = node.source

      if (source?.type !== 'Literal' || typeof source.value !== 'string' || typeOnly(node)) return

      if (presentation.includes(layer) && readsData(source.value)) {
        context.report({ node: source, messageId: 'data', data: { layer, source: source.value } })
      } else if (pure.includes(layer) && REACT_PACKAGES.test(source.value)) {
        context.report({ node: source, messageId: 'react', data: { layer, source: source.value } })
      }
    }

    return { ImportDeclaration: visit, ExportNamedDeclaration: visit, ExportAllDeclaration: visit, ImportExpression: visit }
  },
}
