/**
 * The entries of a reading history to resume: the most recent chapter of each novel, in the history's order, at most
 * `limit` of them.
 */
export function latestPerNovel<T extends { novelId: number }>(entries: readonly T[], limit: number): T[] {
  const seen = new Set<number>()
  const latest: T[] = []

  for (const entry of entries) {
    if (latest.length >= limit) break

    if (seen.has(entry.novelId)) continue
    seen.add(entry.novelId)
    latest.push(entry)
  }

  return latest
}
