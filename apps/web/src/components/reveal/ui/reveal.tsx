import { domAnimation, LazyMotion, m, useReducedMotion } from 'motion/react'
import type { ReactNode } from 'react'

const DEFAULT_OFFSET_PX = 16

interface RevealProps {
  children: ReactNode
  className?: string
  /** Seconds before it appears, to stagger several blocks. */
  delay?: number
  /** How far below its place it starts, in pixels. */
  y?: number
}

/** Fades a block in the first time it enters the viewport; renders it still when the reader asked for reduced motion. */
export function Reveal({ children, className, delay = 0, y: offset = DEFAULT_OFFSET_PX }: Readonly<RevealProps>) {
  const reduce = useReducedMotion()

  if (reduce === true) {
    return <div className={className}>{children}</div>
  }

  // `m` with the animation features only: `motion` would also ship the layout and drag code it fetches on demand.
  return (
    <LazyMotion features={domAnimation}>
      <m.div
        className={className}
        initial={{ opacity: 0, y: offset }}
        whileInView={{ opacity: 1, y: 0 }}
        viewport={{ once: true, margin: '-60px' }}
        transition={{ duration: 0.5, delay, ease: [0.22, 1, 0.36, 1] }}
      >
        {children}
      </m.div>
    </LazyMotion>
  )
}
