import { ArrowRight01Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

type SectionAction = { label: string; to: string; onClick?: never } | { label: string; onClick: () => void; to?: never }

interface SectionHeaderProps {
  title: string
  /** A small icon in a badge before the title. */
  icon?: IconSvgElement
  /** The "see all" link or button on the right. */
  action?: SectionAction
  className?: string
}

const ACTION_CLASS =
  'group inline-flex items-center gap-1 text-xs font-semibold uppercase tracking-wider text-muted-foreground transition-colors hover:text-foreground'

function ActionArrow() {
  return <Icon icon={ArrowRight01Icon} size={14} strokeWidth={2.5} className='transition-transform group-hover:translate-x-0.5' />
}

function HeaderAction({ action }: Readonly<{ action: SectionAction }>) {
  if (action.to !== undefined) {
    return (
      <Link to={action.to} className={ACTION_CLASS}>
        {action.label}
        <ActionArrow />
      </Link>
    )
  }

  return (
    <button type='button' onClick={action.onClick} className={ACTION_CLASS}>
      {action.label}
      <ActionArrow />
    </button>
  )
}

/** The header of a section: an icon badge, the display title, and a "see all" action. */
export function SectionHeader({ title, icon, action, className }: Readonly<SectionHeaderProps>) {
  return (
    <div className={cn('mb-4 flex items-end justify-between gap-4', className)}>
      <h2 className='flex items-center gap-2.5 font-heading text-xl font-bold tracking-tight sm:text-2xl'>
        {icon !== undefined && (
          <span className='grid size-8 place-items-center rounded-lg bg-primary/12 text-primary'>
            <Icon icon={icon} size={18} strokeWidth={2} />
          </span>
        )}
        {title}
      </h2>

      {action !== undefined && <HeaderAction action={action} />}
    </div>
  )
}
