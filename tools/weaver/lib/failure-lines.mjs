/**
 * Tells the failures a unit of work added from the ones the project already had, from what the same command printed on
 * the unit's work and on its base. A failure is its file and its message: its position moves whenever lines are added
 * above it, and says nothing.
 */

// Lines that change from one run to the next without saying anything about the code: npm echoes and Gradle task
// headers, timings, totals, Gradle's build outcome and its advice.
const NOISE = [
  /^>/,
  /Done in/,
  /\d(?:\.\d+)? ?m?s$/,
  /^✖ \d+ problems?\b/,
  /^\d+ actionable tasks?:/,
  /^BUILD (?:SUCCESSFUL|FAILED)\b/,
  /^Successfully generated \w+ at /,
  /^\* (?:Try|Get more help|What went wrong):?/,
  /^Run with --(?:stacktrace|info|debug|scan)/,
]
const FILE_LINE = /^[\w./\\ -]+\.(?:[cm]?[jt]sx?|json|css)$/
// A Kotlin, Java or Gradle file, wherever its position stands in the line: `e: file:///a/B.kt:12:5 message`.
const JVM_POSITION = /(\.(?:kt|kts|java|gradle)):\d+(?::\d+)?/g
const TSC_LOCATION = /^([^\s(]+)\(\d+,\d+\)/
const COLON_LOCATION = /^([^\s:]+):\d+(?::\d+)?(?=[:\s]|$)/

const withoutPosition = (line) =>
  line
    .replace(/^\d+:\d+\s+/, '')
    .replace(TSC_LOCATION, '$1')
    .replace(COLON_LOCATION, '$1')
    .replace(JVM_POSITION, '$1')

function failureLines(output, dir) {
  const lines = []
  let file = ''

  for (const original of output.split('\n')) {
    const line = original.replaceAll(dir, '').trim()

    if (line.length === 0 || NOISE.some((noise) => noise.test(line))) continue
    if (FILE_LINE.test(line)) file = line

    // ESLint names the file once, above its diagnostics: each one is told apart by the file it stands under.
    const underFile = file !== '' && /^\d+:\d+\s+(error|warning)\b/.test(line)

    lines.push(underFile ? `${file}: ${withoutPosition(line)}` : withoutPosition(line))
  }

  return lines
}

/**
 * The lines of `end` that `base` does not account for, each line of the base accounting for one that says the same.
 * `endDir` and `baseDir` are the folders the two runs were made in, which their paths start with.
 */
export function addedFailureLines(end, base, endDir, baseDir) {
  const remaining = new Map()

  for (const line of failureLines(base, baseDir)) remaining.set(line, (remaining.get(line) ?? 0) + 1)

  return failureLines(end, endDir).filter((line) => {
    const count = remaining.get(line) ?? 0

    if (count === 0) return true

    remaining.set(line, count - 1)

    return false
  })
}
