import { queryOptions, type Query } from '@tanstack/react-query'
import { call, type ApiResponse, type OptionsArg } from './api.call'
import type { ApiPath, Operation } from './api.paths'

const PATH_INDEX = 2

function pathOf(key: readonly unknown[]): string | undefined {
  const path = key[PATH_INDEX]

  return key[0] === 'api' && typeof path === 'string' ? path : undefined
}

function covers(prefix: string, path: string): boolean {
  return path === prefix || path.startsWith(prefix.endsWith('/') ? prefix : `${prefix}/`)
}

/**
 * The query definition of one GET operation: its key is `['api', 'get', path, request]`, so two reads of the same
 * operation with the same parameters share one cache entry wherever they are declared.
 */
export function readOptions<P extends ApiPath<'get'>>(path: P, ...args: OptionsArg<Operation<P, 'get'>>) {
  // TanStack Query owns cancellation: a caller's signal must not enter the cache key.
  const request: Record<string, unknown> = { ...(args[0] ?? {}) }

  delete request.signal

  const run = (signal?: AbortSignal): Promise<ApiResponse<P, 'get'>> =>
    call('get', path, ...([{ ...request, signal }] as unknown as OptionsArg<Operation<P, 'get'>>))

  return {
    ...queryOptions({ queryKey: ['api', 'get', path, request] as const, queryFn: ({ signal }) => run(signal) }),
    run,
  }
}

/**
 * An invalidation filter: every read whose path is one of the prefixes or lies under it.
 *
 * @public the invalidation filter of the mutations the domain features move onto this transport.
 */
export function under(...prefixes: string[]) {
  return {
    predicate: (query: Query) => {
      const path = pathOf(query.queryKey)

      return path !== undefined && prefixes.some((prefix) => covers(prefix, path))
    },
  }
}

/**
 * An invalidation filter: every read of exactly these paths, whatever its parameters.
 *
 * @public the invalidation filter of the mutations the domain features move onto this transport.
 */
export function exact(...paths: ApiPath<'get'>[]) {
  return {
    predicate: (query: Query) => {
      const path = pathOf(query.queryKey)

      return path !== undefined && paths.some((candidate) => candidate === path)
    },
  }
}
