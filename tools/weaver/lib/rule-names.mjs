/**
 * The checks of this project name a rule by a code (`N1`, `B7-free-function`); Weaver knows it by the name it has in
 * `.weaver/project/checks.json`. The entries given to a check say which name each code takes:
 *
 * - `N1=kebab-case-file-names` names the rule wherever the code appears;
 * - `review:H8=moved-tests` only among the review items, for a code that blocks in one case and is listed for the
 *   owner in another.
 *
 * A code also names its variants: `B7` covers `B7-free-function`, and the variant stays in the message. A rule that
 * already has a name, such as an ast-grep rule id, needs no entry.
 */
const REVIEW = 'review:'

export function ruleNames(entries) {
  const names = { failures: new Map(), review: new Map() }
  const read = (entry) => {
    const [code, name] = entry.split('=')

    if (!code || !name) throw new Error(`"${entry}" is not CODE=name`)

    return [code, name]
  }

  for (const entry of entries.filter((item) => !item.startsWith(REVIEW))) {
    names.failures.set(...read(entry))
    names.review.set(...read(entry))
  }

  for (const entry of entries.filter((item) => item.startsWith(REVIEW))) names.review.set(...read(entry.slice(REVIEW.length)))

  return names
}

/** The finding as Weaver reads it: its rule by name, and its code kept in the message when the name covers variants. */
export function named(finding, names) {
  const exact = names.get(finding.rule)

  if (exact !== undefined) return { ...finding, rule: exact }

  const family = names.get(finding.rule.split('-')[0])

  return family === undefined ? finding : { ...finding, rule: family, message: `[${finding.rule}] ${finding.message}` }
}
