// declaration-runs: more than `max` declarations glued together is a block that computes something worth a name.
const DEFAULT_MAX = 5

export const declarationRun = {
  meta: {
    type: 'suggestion',
    schema: [{ type: 'object', properties: { max: { type: 'integer', minimum: 2 } }, additionalProperties: false }],
    messages: {
      run: '{{ count }} declarations in a row with nothing between them. Extract what they compute, or split them into groups.',
    },
  },
  create(context) {
    const max = context.options[0]?.max ?? DEFAULT_MAX

    const check = (statements) => {
      let run = []
      let previousEnd = -2

      const flush = () => {
        if (run.length > max) context.report({ node: run[0], messageId: 'run', data: { count: String(run.length) } })
        run = []
      }

      for (const statement of statements) {
        const glued = statement.loc.start.line === previousEnd + 1

        if (statement.type !== 'VariableDeclaration') flush()
        else {
          if (!glued) flush()
          run.push(statement)
        }

        previousEnd = statement.loc.end.line
      }

      flush()
    }

    return {
      Program: (node) => check(node.body),
      BlockStatement: (node) => check(node.body),
      StaticBlock: (node) => check(node.body),
      SwitchCase: (node) => check(node.consequent),
    }
  },
}
