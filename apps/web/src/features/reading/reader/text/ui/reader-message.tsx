import type { ReactNode } from 'react'

/** A line in place of the chapter: while it loads, or why it cannot be shown. */
export function ReaderMessage({ children }: Readonly<{ children: ReactNode }>) {
  return (
    <p className='py-20 text-center text-sm' style={{ color: 'var(--reader-fg)', opacity: 0.7 }}>
      {children}
    </p>
  )
}
