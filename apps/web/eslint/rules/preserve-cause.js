// rethrow-keeps-cause: an error thrown from a `catch` carries the caught error. The core `preserve-caught-error` checks built-in
// errors only; this rule covers the subclasses of the web client, which may take the cause in any argument.
import { BUILT_IN_ERRORS } from './built-in-errors.js'

const FUNCTION_TYPES = new Set(['FunctionDeclaration', 'FunctionExpression', 'ArrowFunctionExpression'])

function enclosingCatch(ancestors) {
  for (let index = ancestors.length - 1; index >= 0; index -= 1) {
    const ancestor = ancestors[index]

    if (FUNCTION_TYPES.has(ancestor.type)) return null
    if (ancestor.type === 'CatchClause') return ancestor
  }

  return null
}

const within = (inner, outer) => inner.range[0] >= outer.range[0] && inner.range[1] <= outer.range[1]

export const preserveCause = {
  meta: {
    type: 'problem',
    schema: [],
    messages: {
      unbound: 'Bind the caught error (`catch (error)`) and pass it to {{ name }} as its cause.',
      missing: 'Pass the caught error to {{ name }} as its cause.',
    },
  },
  create(context) {
    const { sourceCode } = context

    return {
      'ThrowStatement > NewExpression'(node) {
        if (node.callee.type !== 'Identifier' || BUILT_IN_ERRORS.has(node.callee.name)) return

        const handler = enclosingCatch(sourceCode.getAncestors(node))

        if (!handler) return

        const data = { name: node.callee.name }

        if (handler.param?.type !== 'Identifier') {
          if (!handler.param) context.report({ node, messageId: 'unbound', data })

          return
        }

        const [caught] = sourceCode.getDeclaredVariables(handler)
        const passed = caught?.references.some((reference) => node.arguments.some((argument) => within(reference.identifier, argument)))

        if (!passed) context.report({ node, messageId: 'missing', data })
      },
    }
  },
}
