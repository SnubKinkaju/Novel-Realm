// The import boundaries between the layers of the web client, as one rule with its own name rather than entries of
// `no-restricted-imports`, which flat config replaces per block instead of merging.
import { importVisitors, resolveSpecifier, webPathOf } from './web-paths.js'

const FEATURE = /^src\/features(?:\/([^/]+))?(?:\/|$)/
const MODULE = /^src\/modules(?:\/|$)/
const LAYER = /^src\/([^/]+)(?:\/|$)/
// The entry index.html loads: the one file that may import the layer that assembles the others.
const ENTRY = 'src/main.tsx'

/**
 * no-cross-domain-imports: a feature and its pages reach their own domain's features, never a foreign domain's; a brick
 * two domains need is a module when it holds data or state, and lives in @/components or @/hooks when it only presents.
 * shared-layers-import-no-feature: the shared layers never import a feature. Not layering purity: a barrel is an import
 * of everything behind it, so one hook borrowed from a feature drags its whole UI tree into the chunk every visitor
 * downloads before signing in.
 * module-boundaries: the layers below the modules never import one, since what needs a module's state belongs in it.
 * app-imported-by-main-only: nothing outside app/ imports it but the entry, main.tsx: app/ assembles the other layers,
 * so what one of them needs from it lives in a lower layer or a module, or comes in as a prop.
 */
export const importBoundaries = {
  meta: {
    type: 'problem',
    schema: [
      {
        type: 'object',
        properties: {
          domains: { type: 'array', items: { type: 'string' } },
          sharedLayers: { type: 'array', items: { type: 'string' } },
          lowerLayers: { type: 'array', items: { type: 'string' } },
          topLayers: { type: 'array', items: { type: 'string' } },
        },
        additionalProperties: false,
      },
    ],
    messages: {
      domain:
        "Cross-domain feature import: a domain never imports another domain's features. Promote the shared brick to a module (@/modules) when it holds data or state, or to @/components or @/hooks when it only presents.",
      shared:
        'A shared layer must not import a feature (and least of all its barrel — that pulls the whole feature into the shell chunk). Promote the shared piece to @/modules, @/lib, @/hooks or @/components instead.',
      module: 'components/, hooks/ and lib/ never import a module: the code that needs its state belongs in that module.',
      top: '{{ layer }}/ assembles the other layers, so nothing outside it imports it but main.tsx. Move what you need down to @/lib, @/hooks, @/components or a module, or take it as a prop.',
    },
  },
  create(context) {
    const { domains = [], sharedLayers = [], lowerLayers = [], topLayers = [] } = context.options[0] ?? {}
    const importer = webPathOf(context.filename)

    if (importer === null) return {}

    const ownDomain = /^src\/(?:features|pages)\/([^/]+)\//.exec(importer)?.[1]
    const inDomain = ownDomain !== undefined && domains.includes(ownDomain)
    const inSharedLayer = sharedLayers.some((layer) => importer.startsWith(`src/${layer}/`))
    const inLowerLayer = lowerLayers.some((layer) => importer.startsWith(`src/${layer}/`))

    return importVisitors((source) => {
      const target = resolveSpecifier(source.value, importer)?.target
      const layer = target === undefined ? undefined : LAYER.exec(target)?.[1]

      if (layer !== undefined && topLayers.includes(layer) && importer !== ENTRY && !importer.startsWith(`src/${layer}/`)) {
        context.report({ node: source, messageId: 'top', data: { layer } })

        return
      }

      if (inLowerLayer && target !== undefined && MODULE.test(target)) {
        context.report({ node: source, messageId: 'module' })

        return
      }

      const feature = target === undefined ? null : FEATURE.exec(target)

      if (feature === null) return
      const foreignDomain = inDomain && feature[1] !== ownDomain && domains.includes(feature[1] ?? '')

      if (inSharedLayer) context.report({ node: source, messageId: 'shared' })
      else if (foreignDomain) context.report({ node: source, messageId: 'domain' })
    })
  },
}
