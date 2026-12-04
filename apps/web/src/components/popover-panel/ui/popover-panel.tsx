import { motion } from 'motion/react'
import type { ReactNode } from 'react'

interface PopoverPanelProps {
  className: string
  children: ReactNode
}

/** The menu panel a popover drops: it fades and slides in under its trigger. Render it inside an AnimatePresence. */
export function PopoverPanel({ className, children }: Readonly<PopoverPanelProps>) {
  return (
    <motion.div
      initial={{ opacity: 0, y: -6, scale: 0.96 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={{ opacity: 0, y: -4, scale: 0.97 }}
      transition={{ duration: 0.15, ease: 'easeOut' }}
      role='menu'
      className={className}
    >
      {children}
    </motion.div>
  )
}
