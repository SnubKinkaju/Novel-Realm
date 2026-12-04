import type { ReactNode } from 'react'

/** What a region reads of a query: a TanStack Query result fits it as it is. */
export interface RegionRead<T> {
  data: T | undefined
  error: Error | null
}

interface AsyncRegionProps<T> {
  read: RegionRead<T>
  /** Shown until the first answer arrives. */
  pending: ReactNode
  /** Shown when the read failed before any answer; nothing by default. */
  failed?: ((error: Error) => ReactNode) | undefined
  /** Shown in place of the content when `isEmpty` holds for the answer. */
  empty?: ReactNode
  isEmpty?: ((data: T) => boolean) | undefined
  children: (data: T) => ReactNode
}

/**
 * The loading, failed, empty and loaded states of one read, in that order of precedence once an answer exists: an
 * answer already shown stays when a later refresh fails, so the failure only shows before the first answer.
 */
export function AsyncRegion<T>({ read, pending, failed, empty, isEmpty, children }: Readonly<AsyncRegionProps<T>>) {
  if (read.data !== undefined) return isEmpty?.(read.data) === true ? empty : children(read.data)

  if (read.error !== null) return failed?.(read.error) ?? null

  return pending
}
