import type { ReactNode } from 'react'

export function MenuSectionLabel({ children }: Readonly<{ children: ReactNode }>) {
  return <p className='px-2 text-[10px] font-semibold uppercase tracking-[0.14em] text-muted-foreground'>{children}</p>
}
