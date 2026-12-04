// no-index-key, scope-aware: a `key` that reads the index parameter of a map, flatMap or Array.from callback. A placeholder
// list whose callback ignores its item (`(_, index) =>`) has nothing else to key by, so it is exempt. A lookup by
// index (`ids[index]`) reads an identity, not the position.
const isIndexParameter = (sourceCode) => (definition) => {
  if (definition.type !== 'Parameter') return false

  const callback = definition.node
  const call = callback.parent

  if (callback.params.indexOf(definition.name) !== 1) return false
  if (callback.params[0]?.type === 'Identifier' && callback.params[0].name.startsWith('_')) return false
  if (call?.type !== 'CallExpression' || !call.arguments.includes(callback)) return false

  const callee = sourceCode.getText(call.callee)

  return /\.(map|flatMap)$/.test(callee) || callee === 'Array.from'
}

function resolveVariable(scope, name) {
  for (let current = scope; current; current = current.upper) {
    const variable = current.set.get(name)

    if (variable) return variable
  }

  return null
}

export const noIndexKey = {
  meta: {
    type: 'problem',
    schema: [],
    messages: { index: 'An array index used as `key` ties state to a position. Key by a stable identity.' },
  },
  create(context) {
    const { sourceCode } = context

    return {
      'JSXAttribute[name.name="key"] Identifier'(node) {
        if (node.parent.type === 'MemberExpression' && node.parent.property === node) return

        const variable = resolveVariable(sourceCode.getScope(node), node.name)

        if (variable?.defs.some(isIndexParameter(sourceCode))) context.report({ node, messageId: 'index' })
      },
    }
  },
}
