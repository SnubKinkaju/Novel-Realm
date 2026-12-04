/** How often a read is refreshed while something it shows is moving, such as an import in progress. */
export const LIVE_POLL_MS = 2_000

/** How often a read is refreshed while nothing moves, or after it failed. */
export const SLOW_POLL_MS = 5_000
