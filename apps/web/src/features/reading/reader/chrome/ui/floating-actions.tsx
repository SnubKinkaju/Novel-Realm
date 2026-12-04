import { ArrowUp01Icon, Settings02Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import { fadedForeground, foregroundOverBackground } from '../../screen/lib/reader-colors.helpers'

interface FloatingActionsProps {
  showBackToTop: boolean
  onOpenSettings: () => void
}

function FloatingButton({ icon, label, onClick }: Readonly<{ icon: IconSvgElement; label: string; onClick: () => void }>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-label={label}
      title={label}
      className='grid size-11 place-items-center rounded-full border shadow-lg backdrop-blur transition hover:scale-105 motion-reduce:transition-none'
      style={{ color: 'var(--reader-fg)', background: foregroundOverBackground(12), borderColor: fadedForeground(15) }}
    >
      <Icon icon={icon} size={20} />
    </button>
  )
}

function scrollToTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

/** The buttons in the bottom corner, which stay within reach however far the reader scrolled. */
export function FloatingActions({ showBackToTop, onOpenSettings }: Readonly<FloatingActionsProps>) {
  return (
    <div className='fixed bottom-5 right-5 z-40 flex flex-col gap-2.5'>
      {showBackToTop && <FloatingButton icon={ArrowUp01Icon} label='Haut de page' onClick={scrollToTop} />}
      <FloatingButton icon={Settings02Icon} label='Réglages de lecture' onClick={onOpenSettings} />
    </div>
  )
}
