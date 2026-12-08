import { Cancel01Icon } from '@hugeicons/core-free-icons'
import { AnimatePresence, domAnimation, LazyMotion, m } from 'motion/react'
import { useEffect, type ReactNode } from 'react'
import { Icon } from '@/components/icon/ui/icon'

interface ModalProps {
  open: boolean
  onClose: () => void
  title: string
  description?: string | undefined
  children: ReactNode
}

/** A dialog over a blurred backdrop; a click on the backdrop, the cross or Escape closes it. */
export function Modal({ open, onClose, title, description, children }: Readonly<ModalProps>) {
  useEffect(() => {
    if (!open) return undefined

    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') onClose()
    }

    document.addEventListener('keydown', closeOnEscape)

    return () => {
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [open, onClose])

  // `m` with the animation features only: `motion` would also ship the layout and drag code it fetches on demand.
  return (
    <LazyMotion features={domAnimation}>
      <AnimatePresence>
        {open && (
          <m.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.15 }}
            className='fixed inset-0 z-50 grid place-items-center bg-background/70 p-4 backdrop-blur-sm'
            onClick={onClose}
            role='presentation'
          >
            <m.div
              initial={{ opacity: 0, y: 12, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: 8, scale: 0.97 }}
              transition={{ duration: 0.18, ease: 'easeOut' }}
              className='relative w-full max-w-md rounded-2xl border border-border bg-popover p-6 shadow-2xl shadow-background/60'
              onClick={(event) => {
                event.stopPropagation()
              }}
              role='dialog'
              aria-modal='true'
              aria-label={title}
            >
              <button
                type='button'
                onClick={onClose}
                aria-label='Fermer'
                className='absolute right-4 top-4 grid size-8 place-items-center rounded-full text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
              >
                <Icon icon={Cancel01Icon} size={16} />
              </button>

              <h2 className='pr-8 font-heading text-lg font-bold tracking-tight'>{title}</h2>
              {description !== undefined && description !== '' && <p className='mt-1 text-sm text-muted-foreground'>{description}</p>}
              <div className='mt-4'>{children}</div>
            </m.div>
          </m.div>
        )}
      </AnimatePresence>
    </LazyMotion>
  )
}
