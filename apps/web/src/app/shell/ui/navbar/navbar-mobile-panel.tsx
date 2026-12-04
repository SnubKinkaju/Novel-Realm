import { Logout01Icon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import type { UserResponse } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'
import { MobileNavLinks } from './navbar-links'
import { NavbarSearch } from './navbar-search'

interface NavbarMobilePanelProps {
  user: UserResponse
  search: { term: string; onTermChange: (term: string) => void; onSearch: () => void }
  onClose: () => void
  onSignOut: () => void
}

/** The panel the burger opens on a phone: search, the sections, the account and signing out. */
export function NavbarMobilePanel({ user, search, onClose, onSignOut }: Readonly<NavbarMobilePanelProps>) {
  return (
    <div className='border-t border-border bg-background md:hidden'>
      <div className='mx-auto max-w-7xl space-y-3 px-4 py-4'>
        <NavbarSearch term={search.term} onTermChange={search.onTermChange} onSearch={search.onSearch} />
        <MobileNavLinks admin={user.admin} onNavigate={onClose} />
        <div className='flex items-center justify-between border-t border-border pt-3'>
          <Link to={paths.profile} onClick={onClose} className='flex items-center gap-2 text-sm font-semibold'>
            <UserAvatar pseudo={user.pseudo} avatarUrl={user.avatarUrl} className='size-8' />
            {user.pseudo}
          </Link>
          <button
            type='button'
            onClick={onSignOut}
            className='flex items-center gap-2 rounded-full bg-secondary px-4 py-2 text-sm font-semibold text-muted-foreground transition-colors hover:text-foreground'
          >
            <Icon icon={Logout01Icon} size={18} />
            Déconnexion
          </button>
        </div>
      </div>
    </div>
  )
}
