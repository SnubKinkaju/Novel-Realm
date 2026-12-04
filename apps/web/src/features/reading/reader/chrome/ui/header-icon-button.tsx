import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

interface HeaderIconButtonProps {
  icon: IconSvgElement
  label: string
  onClick: () => void
  /** A toggle's state: pressed, it shows in the accent. */
  pressed?: boolean
}

export function HeaderIconButton({ icon, label, onClick, pressed }: Readonly<HeaderIconButtonProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-label={label}
      aria-pressed={pressed}
      title={label}
      className={cn(
        'grid size-9 place-items-center rounded-full transition-opacity',
        pressed === true ? 'opacity-100' : 'opacity-70 hover:opacity-100',
      )}
      style={{ color: 'var(--reader-fg)' }}
    >
      <Icon icon={icon} size={19} className={pressed === true ? 'text-primary' : undefined} />
    </button>
  )
}
