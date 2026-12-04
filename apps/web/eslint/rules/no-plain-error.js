// dedicated-error-classes: a new error case gets a dedicated Error subclass. A state that cannot happen throws the
// shared InvariantError.
import { BUILT_IN_ERRORS } from './built-in-errors.js'

export const noPlainError = {
  meta: {
    type: 'problem',
    schema: [],
    messages: {
      plain:
        'Give this error case a dedicated Error subclass, or throw InvariantError for a state that cannot happen, instead of a built-in {{ name }}.',
    },
  },
  create(context) {
    const report = (node) => {
      if (node.callee.type === 'Identifier' && BUILT_IN_ERRORS.has(node.callee.name)) {
        context.report({ node, messageId: 'plain', data: { name: node.callee.name } })
      }
    }

    return {
      NewExpression: report,
      'ThrowStatement > CallExpression': report,
    }
  },
}
