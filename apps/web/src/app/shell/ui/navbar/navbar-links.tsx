import { Bookshelf01Icon, Clock01Icon, Compass01Icon, Home01Icon, Settings02Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { NavLink } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'
import { paths } from '@/lib/routing/paths.constants'

interface NavItem {
  label: string
  to: string
  end: boolean
  icon: IconSvgElement
}

const NAV_ITEMS: readonly NavItem[] = [
  { label: 'Accueil', to: paths.home, end: true, icon: Home01Icon },
  { label: 'Explorer', to: paths.explorer, end: false, icon: Compass01Icon },
  { label: 'Bibliothèque', to: paths.library, end: false, icon: Bookshelf01Icon },
  { label: 'Historique', to: paths.history, end: false, icon: Clock01Icon },
]

const ADMIN_ITEM: NavItem = { label: 'Admin', to: paths.admin, end: false, icon: Settings02Icon }

const activeClass = (isActive: boolean) =>
  isActive ? 'bg-foreground/10 text-foreground' : 'text-muted-foreground hover:bg-foreground/5 hover:text-foreground'

/** The sections of the site, as pills in the desktop bar. */
export function DesktopNavLinks() {
  return (
    <nav className='hidden items-center gap-1 md:flex'>
      {NAV_ITEMS.map((item) => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.end}
          className={({ isActive }) =>
            cn('inline-flex items-center gap-2 rounded-full px-3.5 py-2 text-sm font-semibold transition-colors', activeClass(isActive))
          }
        >
          {item.label}
        </NavLink>
      ))}
    </nav>
  )
}

interface MobileNavLinksProps {
  admin: boolean
  onNavigate: () => void
}

/** The sections of the site as rows of the mobile panel, the admin page included for an administrator. */
export function MobileNavLinks({ admin, onNavigate }: Readonly<MobileNavLinksProps>) {
  const items = admin ? [...NAV_ITEMS, ADMIN_ITEM] : NAV_ITEMS

  return (
    <nav className='flex flex-col gap-1'>
      {items.map((item) => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.end}
          onClick={onNavigate}
          className={({ isActive }) =>
            cn('flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-semibold transition-colors', activeClass(isActive))
          }
        >
          <Icon icon={item.icon} size={19} />
          {item.label}
        </NavLink>
      ))}
    </nav>
  )
}
