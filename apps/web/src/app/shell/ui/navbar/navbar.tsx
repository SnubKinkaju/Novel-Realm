import { BookOpen01Icon, Cancel01Icon, Menu01Icon, Notification03Icon } from '@hugeicons/core-free-icons'
import { useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { paths } from '@/lib/routing/paths.constants'
import { useSession } from '@/modules/session'
import { useSearchShortcut } from '../../hooks/use-search-shortcut'
import { useSignOutAndLeave } from '../../hooks/use-sign-out'
import { NavbarAccountMenu } from './navbar-account-menu'
import { DesktopNavLinks } from './navbar-links'
import { NavbarMobilePanel } from './navbar-mobile-panel'
import { NavbarSearch } from './navbar-search'

function Brand() {
  return (
    <Link to={paths.home} aria-label='Accueil' className='flex items-center gap-2'>
      <span className='grid size-9 place-items-center rounded-xl bg-linear-to-br from-primary to-primary-active text-primary-foreground shadow-lg shadow-primary/30'>
        <Icon icon={BookOpen01Icon} size={19} strokeWidth={2.4} />
      </span>
      <span className='hidden font-heading text-lg font-extrabold tracking-tight sm:block'>
        Novel<span className='text-primary'>Realm</span>
      </span>
    </Link>
  )
}

/** The bar of the signed-in pages: brand, sections, search, notifications and the account. */
export function Navbar() {
  const user = useSession()
  const navigate = useNavigate()
  const signOut = useSignOutAndLeave()

  const [mobileOpen, setMobileOpen] = useState(false)
  const [term, setTerm] = useState('')
  const searchField = useRef<HTMLInputElement>(null)

  useSearchShortcut(searchField)

  function search() {
    const query = term.trim()

    void navigate(query === '' ? paths.explorer : `${paths.explorer}?q=${encodeURIComponent(query)}`)
    setMobileOpen(false)
  }

  return (
    <header className='sticky top-0 z-40 border-b border-border/70 bg-background/80 backdrop-blur-xl'>
      <div className='mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6'>
        <div className='flex items-center gap-6'>
          <Brand />
          <DesktopNavLinks />
        </div>

        <div className='flex items-center gap-2'>
          <NavbarSearch term={term} onTermChange={setTerm} onSearch={search} shortcut={searchField} />

          <button
            type='button'
            aria-label='Notifications'
            title='Notifications (bientôt)'
            className='hidden size-9 place-items-center rounded-full text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground md:grid'
          >
            <Icon icon={Notification03Icon} size={20} />
          </button>

          {user !== null && <NavbarAccountMenu user={user} onSignOut={signOut} />}

          <button
            type='button'
            onClick={() => {
              setMobileOpen((wasOpen) => !wasOpen)
            }}
            aria-label='Menu'
            aria-expanded={mobileOpen}
            className='grid size-9 place-items-center rounded-full text-foreground transition-colors hover:bg-secondary md:hidden'
          >
            <Icon icon={mobileOpen ? Cancel01Icon : Menu01Icon} size={22} />
          </button>
        </div>
      </div>

      {mobileOpen && user !== null && (
        <NavbarMobilePanel
          user={user}
          search={{ term, onTermChange: setTerm, onSearch: search }}
          onClose={() => {
            setMobileOpen(false)
          }}
          onSignOut={signOut}
        />
      )}
    </header>
  )
}
