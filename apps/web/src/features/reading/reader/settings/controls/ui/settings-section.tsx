import type { IconSvgElement } from '@hugeicons/react'
import type { ReactNode } from 'react'
import { Icon } from '@/components/icon/ui/icon'

interface SettingsSectionProps {
  icon: IconSvgElement
  title: string
  children: ReactNode
}

export function SettingsSection({ icon, title, children }: Readonly<SettingsSectionProps>) {
  return (
    <section className='space-y-3'>
      <h3 className='flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-muted-foreground'>
        <Icon icon={icon} size={15} />
        {title}
      </h3>
      {children}
    </section>
  )
}
