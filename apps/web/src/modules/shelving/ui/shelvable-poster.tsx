import type { ReactNode } from 'react'
import { ShelvingMenu } from './shelving-menu'

interface ShelvablePosterProps {
  novelId: number
  /** The poster, a link: the menu sits beside it rather than inside, since a link holds no button. */
  children: ReactNode
}

/** A novel poster with the shelving menu in its top-right corner. */
export function ShelvablePoster({ novelId, children }: Readonly<ShelvablePosterProps>) {
  return (
    <div className='relative'>
      {children}
      <div className='absolute right-3 top-3 z-20'>
        <ShelvingMenu novelId={novelId} />
      </div>
    </div>
  )
}
