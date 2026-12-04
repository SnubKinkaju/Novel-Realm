/**
 * changed-lines-covered: the lines and the branches a unit of work changed are covered by the tests, from the report
 * vitest wrote (`coverage-final.json`). A changed line counts when a statement starts on it, as istanbul counts lines; a
 * branch arm counts when it starts on a changed line.
 */
import { join } from 'node:path'
import { isAddedLine } from './unit.mjs'

export const MIN_COVERAGE = 80

/**
 * Where the source itself branches, as `line:column`: the arms of if/else, ?:, &&, ||, ??, the switch cases and the
 * default parameters. A transform of the build, such as a compiler plugin, may give v8 branches the source does not
 * have; only an arm that starts at one of these places is the author's. `ts` is the TypeScript of the web client.
 */
export function sourceBranchStarts(ts, path, source) {
  const kind = path.endsWith('.tsx') ? ts.ScriptKind.TSX : ts.ScriptKind.TS
  const file = ts.createSourceFile(path, source, ts.ScriptTarget.Latest, true, kind)
  const starts = new Set()
  const logical = new Set([ts.SyntaxKind.AmpersandAmpersandToken, ts.SyntaxKind.BarBarToken, ts.SyntaxKind.QuestionQuestionToken])

  const mark = (node) => {
    const { line, character } = file.getLineAndCharacterOfPosition(node.getStart(file))

    starts.add(`${String(line + 1)}:${String(character)}`)
  }

  const armsOf = (node) => {
    if (ts.isIfStatement(node)) return [node.thenStatement, node.elseStatement ?? node]
    if (ts.isConditionalExpression(node)) return [node.whenTrue, node.whenFalse]
    if (ts.isBinaryExpression(node) && logical.has(node.operatorToken.kind)) return [node.left, node.right]
    if (ts.isCaseClause(node) || ts.isDefaultClause(node)) return [node]
    if (ts.isParameter(node) && node.initializer) return [node.initializer]

    return []
  }

  const visit = (node) => {
    armsOf(node).forEach(mark)
    ts.forEachChild(node, visit)
  }

  visit(file)

  return starts
}

function fileResult(file, data, branchStarts) {
  const lineHits = new Map()

  for (const [id, location] of Object.entries(data.statementMap)) {
    lineHits.set(location.start.line, Math.max(lineHits.get(location.start.line) ?? 0, data.s[id] ?? 0))
  }

  const changedLines = [...lineHits.keys()].filter((line) => isAddedLine(file, line)).sort((left, right) => left - right)
  const uncoveredBranches = []
  let branches = 0

  for (const [id, branch] of Object.entries(data.branchMap)) {
    branch.locations.forEach((location, arm) => {
      const line = location.start.line
      const column = location.start.column ?? branch.loc.start.column

      if (!isAddedLine(file, line) || !branchStarts.has(`${String(line)}:${String(column)}`)) return

      branches += 1
      if (data.b[id]?.[arm] === 0) uncoveredBranches.push(`${branch.type}@${String(line)}`)
    })
  }

  return {
    path: file.path,
    lines: changedLines.length,
    uncoveredLines: changedLines.filter((line) => lineHits.get(line) === 0),
    branches,
    uncoveredBranches,
  }
}

const percent = (covered, total) => (total === 0 ? 100 : (covered / total) * 100)

/**
 * `files` are the unit's, `coverage` the report, whose keys are absolute paths, `top` the repository root, and
 * `branchStartsOf(path)` gives where the source of a file of the report branches. A file the report leaves out is outside
 * the coverage scope of vitest.config.ts, and counts for nothing.
 */
export function changedCoverage(files, coverage, top, branchStartsOf) {
  const results = files.flatMap((file) => {
    const absolute = join(top, file.path)
    const data = coverage[absolute]

    return file.status === 'D' || data === undefined ? [] : [fileResult(file, data, branchStartsOf(absolute))]
  })
  const sum = (pick) => results.reduce((total, result) => total + pick(result), 0)
  const lines = { total: sum((result) => result.lines), covered: sum((result) => result.lines - result.uncoveredLines.length) }
  const branches = { total: sum((result) => result.branches), covered: sum((result) => result.branches - result.uncoveredBranches.length) }
  const pass = percent(lines.covered, lines.total) >= MIN_COVERAGE && percent(branches.covered, branches.total) >= MIN_COVERAGE

  return { lines, branches, files: results, pass }
}

export function describeCoverage(result) {
  const ratio = ({ covered, total }) => `${String(covered)}/${String(total)} (${percent(covered, total).toFixed(1)}%)`

  return [
    `changed lines ${ratio(result.lines)}, changed branches ${ratio(result.branches)}, minimum ${String(MIN_COVERAGE)}%`,
    ...result.files.flatMap((file) => [
      ...(file.uncoveredLines.length > 0 ? [`${file.path}: uncovered lines ${file.uncoveredLines.join(', ')}`] : []),
      ...(file.uncoveredBranches.length > 0 ? [`${file.path}: uncovered branches ${file.uncoveredBranches.join(', ')}`] : []),
    ]),
  ].join('\n')
}
