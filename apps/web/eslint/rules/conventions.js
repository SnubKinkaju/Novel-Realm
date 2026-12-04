// Conventions of the web client written as syntax selectors. Each is a rule with its own name rather than an entry of
// `no-restricted-syntax`: flat config replaces that rule per block instead of merging it, so a block adding one
// selector would have to re-list all the others, and forgetting one would switch it off without a sound.

function syntaxRule(selectors, message) {
  return {
    meta: { type: 'problem', schema: [], messages: { restricted: message } },
    create: (context) =>
      Object.fromEntries(selectors.map((selector) => [selector, (node) => context.report({ node, messageId: 'restricted' })])),
  }
}

// dates-through-lib-dates. `toLocaleString` stays allowed: it is mostly number formatting, an accepted gap of a
// name-based rule.
export const noLocaleDateFormat = syntaxRule(
  ['CallExpression[callee.property.name=/^toLocale(Date|Time)String$/]'],
  'Dates are parsed and rendered through @/lib/dates, which owns the locale and the relative times, never a browser-locale formatter.',
)

// no-handwritten-try-catch: pages, features and modules never hand-write try/catch. The error reaches the region that
// shows the read, or the mutation's error handling. A genuine local surface (rollback, state machine, field errors)
// opts out with a reason.
export const noHandwrittenCatch = syntaxRule(
  ['CatchClause'],
  'No hand-written try/catch in pages, features and modules: let the error reach the region that shows the read or the mutation that failed. A real local surface (rollback, state machine, field errors) needs an eslint-disable with a reason.',
)

// query-keys-beside-fetchers: a query key is declared in a `*.queries.ts` beside its fetcher, never at a call site.
// Every API that takes a key counts, not just the hooks: a key written inline in prefetchQuery forks the cache as one in
// useQuery does.
export const noInlineQueryKey = syntaxRule(
  [
    "CallExpression[callee.name=/^(useQuery|useInfiniteQuery|useSuspenseQuery)$/] > ObjectExpression > Property[key.name='queryKey']",
    "CallExpression[callee.property.name=/^(fetchQuery|prefetchQuery|ensureQueryData|fetchInfiniteQuery|prefetchInfiniteQuery)$/] > ObjectExpression > Property[key.name='queryKey']",
  ],
  'Declare the key in a `*.queries.ts` beside its fetcher and spread the definition here: a key written at a call site is how the same endpoint ends up under two cache entries.',
)

// url-state-through-nuqs: nuqs writes with a raw history.pushState and only notifies React Router when `shallow: false`,
// while React Router's history listens to popstate only. Its searchParams are stale after any nuqs write, and an updater
// built on them deletes every nuqs-owned param. Reading location.search for a one-shot deep-link seed is fine.
export const noSearchParams = syntaxRule(
  ["CallExpression[callee.name='useSearchParams']"],
  "Use nuqs (`useQueryState`/`useQueryStates`) for URL state. React Router's searchParams are stale after any nuqs write, so a `setSearchParams` updater silently wipes every nuqs-owned param of the page.",
)
