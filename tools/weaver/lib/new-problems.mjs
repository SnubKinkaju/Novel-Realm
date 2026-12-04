/**
 * What a tool call added to a file, among the problems a tool reports of it (`{ rule, message }`, with whatever else
 * the tool says). A problem counts as old as many times as the file already had it, wherever the call moved it: its
 * line is not what tells it from another.
 */
const keyOf = (problem) => `${problem.rule}\u0001${problem.message}`

export function newProblems(before, after) {
  const known = new Map()

  for (const problem of before) known.set(keyOf(problem), (known.get(keyOf(problem)) ?? 0) + 1)

  return after.filter((problem) => {
    const left = known.get(keyOf(problem)) ?? 0

    known.set(keyOf(problem), left - 1)

    return left <= 0
  })
}
