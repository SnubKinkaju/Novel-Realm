import { Delete02Icon, PencilEdit01Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

interface ActionButtonProps {
  icon: IconSvgElement
  label: string
  onClick: () => void
  className: string
}

interface CategoryActionsProps {
  onRename: () => void
  onDelete: () => void
}

function ActionButton({ icon, label, onClick, className }: Readonly<ActionButtonProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border border-border px-3 py-1.5 text-xs font-semibold text-muted-foreground transition-colors',
        className,
      )}
    >
      <Icon icon={icon} size={14} />
      {label}
    </button>
  )
}

export function CategoryActions({ onRename, onDelete }: Readonly<CategoryActionsProps>) {
  return (
    <div className='flex gap-2'>
      <ActionButton icon={PencilEdit01Icon} label='Renommer' onClick={onRename} className='hover:bg-secondary hover:text-foreground' />
      <ActionButton
        icon={Delete02Icon}
        label='Supprimer'
        onClick={onDelete}
        className='hover:border-destructive/40 hover:bg-destructive/10 hover:text-destructive'
      />
    </div>
  )
}
