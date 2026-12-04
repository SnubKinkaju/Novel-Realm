/**
 * What a failed build of the web client says, compared with what the same build said on the base of the unit of work.
 *
 * Crossing a bundle budget is the unit's failure. Growing a metric that was over its budget already is a note for the
 * owner, because its only remedies, raising the budget or restructuring the chunks, are the owner's decisions. A failure
 * the budget does not explain always fails.
 */
const BUDGET_LINE = /(initial payload|largest chunk|total JavaScript)\b.*? is ([\d.]+) kB gzip/

function budgetOverruns(output) {
  const overruns = new Map()

  for (const line of output.split('\n')) {
    const match = BUDGET_LINE.exec(line)

    if (match) overruns.set(match[1], { value: Number(match[2]), line: line.trim().replace(/^- /, '') })
  }

  return overruns
}

/** Whether a failed build says which budget it crossed: the base has nothing to say about it otherwise. */
export function isExplained(output) {
  return budgetOverruns(output).size > 0
}

/**
 * `end` and `base` are what the two builds printed, `base` empty when that build passed. Gives `{ failures, notes }`:
 * each failure is `{ kind, message }`, its kind being `budget`, or `build` when nothing explains it; a note is the
 * message of a budget that was crossed already and grew.
 */
export function compareBuild(end, base) {
  if (!isExplained(end)) {
    return { failures: [{ kind: 'build', message: end.trim() || 'The build failed without a budget diagnostic.' }], notes: [] }
  }

  const before = budgetOverruns(base)
  const failures = []
  const notes = []

  for (const [metric, { value, line }] of budgetOverruns(end)) {
    const previous = before.get(metric)

    if (previous === undefined) failures.push({ kind: 'budget', message: line })
    else if (value > previous.value) notes.push(`${line}; it was already ${String(previous.value)} kB before the unit of work`)
  }

  return { failures, notes }
}
