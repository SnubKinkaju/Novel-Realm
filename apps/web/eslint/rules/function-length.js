// function-length: ESLint's `max-lines-per-function`, minus React components. A component's length is mostly flat
// markup, which is not what makes code hard to read: its logic stays bounded by `max-statements`, the cognitive
// complexity of SonarJS and `declaration-run`, and its file by `max-lines`. SonarJS's own function-length rule (S138)
// skips components the same way. Hooks, helpers and handlers keep the limit, in `.tsx` files too.
const FUNCTIONS = new Set(['FunctionDeclaration', 'FunctionExpression', 'ArrowFunctionExpression'])
const JSX = new Set(['JSXElement', 'JSXFragment'])

function nameOf(fn) {
  if (fn.id) return fn.id.name

  const { parent } = fn

  return parent.type === 'VariableDeclarator' && parent.id.type === 'Identifier' ? parent.id.name : null
}

// JSX itself, or one of the values a conditional or a logical expression can yield.
function yieldsJsx(node) {
  if (!node) return false
  if (JSX.has(node.type)) return true
  if (node.type === 'ConditionalExpression') return yieldsJsx(node.consequent) || yieldsJsx(node.alternate)

  return node.type === 'LogicalExpression' && (yieldsJsx(node.left) || yieldsJsx(node.right))
}

// Whether one of the function's own returns, not a nested function's, yields JSX.
function returnsJsx(fn) {
  if (fn.body.type !== 'BlockStatement') return yieldsJsx(fn.body)

  const pending = [...fn.body.body]

  while (pending.length > 0) {
    const node = pending.pop()

    if (node.type === 'ReturnStatement' && yieldsJsx(node.argument)) return true

    for (const [key, value] of Object.entries(node)) {
      if (key === 'parent') continue

      for (const child of Array.isArray(value) ? value : [value]) {
        if (child && typeof child.type === 'string' && !FUNCTIONS.has(child.type)) pending.push(child)
      }
    }
  }

  return false
}

function isComponent(fn) {
  return /^[A-Z]/.test(nameOf(fn) ?? '') && returnsJsx(fn)
}

// The lines holding nothing but comments, as a set of line numbers.
function commentOnlyLines(sourceCode) {
  const lines = sourceCode.lines.slice()
  const touched = new Set()

  for (const comment of sourceCode.getAllComments()) {
    const { start, end } = comment.loc

    for (let line = start.line; line <= end.line; line += 1) {
      const text = lines[line - 1]
      const from = line === start.line ? start.column : 0
      const to = line === end.line ? end.column : text.length

      lines[line - 1] = text.slice(0, from) + ' '.repeat(to - from) + text.slice(to)
      touched.add(line)
    }
  }

  return new Set([...touched].filter((line) => lines[line - 1].trim() === ''))
}

function describe(fn) {
  const name = nameOf(fn)
  const kind = fn.type === 'ArrowFunctionExpression' ? 'Arrow function' : 'Function'

  return name ? `${kind} '${name}'` : kind
}

const isIife = (fn) => fn.parent.type === 'CallExpression' && fn.parent.callee === fn

export const functionLength = {
  meta: {
    type: 'suggestion',
    docs: { description: 'max-lines-per-function, except for React components' },
    schema: [
      {
        type: 'object',
        properties: {
          max: { type: 'integer', minimum: 0 },
          skipBlankLines: { type: 'boolean' },
          skipComments: { type: 'boolean' },
        },
        additionalProperties: false,
      },
    ],
    messages: { exceed: '{{name}} has too many lines ({{lineCount}}). Maximum allowed is {{maxLines}}.' },
  },
  create(context) {
    const { max = 50, skipBlankLines = false, skipComments = false } = context.options[0] ?? {}
    const { sourceCode } = context
    const comments = skipComments ? commentOnlyLines(sourceCode) : new Set()

    const check = (fn) => {
      if (isIife(fn) || isComponent(fn)) return

      let lineCount = 0

      for (let line = fn.loc.start.line; line <= fn.loc.end.line; line += 1) {
        const blank = skipBlankLines && sourceCode.lines[line - 1].trim() === ''

        if (!blank && !comments.has(line)) lineCount += 1
      }

      if (lineCount > max) {
        context.report({ node: fn, messageId: 'exceed', data: { name: describe(fn), lineCount, maxLines: max } })
      }
    }

    return { FunctionDeclaration: check, FunctionExpression: check, ArrowFunctionExpression: check }
  },
}
