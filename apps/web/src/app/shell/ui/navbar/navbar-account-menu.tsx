import { ArrowDown01Icon, Logout01Icon, Settings02Icon, UserIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { useCallback, useRef, useState, type ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import { useDismiss } from '@/hooks/use-dismiss'
import type { UserResponse } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { paths } from '@/lib/routing/paths.constants'

const MENU_ROW =
  'flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'

function MenuLink({
  to,
  icon,
  children,
  onClick,
}: Readonly<{ to: string; icon: IconSvgElement; children: ReactNode; onClick: () => void }>) {
  return (
    <Link to={to} onClick={onClick} className={MENU_ROW}>
      <Icon icon={icon} size={18} />
      {children}
    </Link>
  )
}

interface NavbarAccountMenuProps {
  user: UserResponse
  onSignOut: () => void
}

/** The account's avatar in the desktop bar, opening a menu: the account page, the admin page, signing out. */
export function NavbarAccountMenu({ user, onSignOut }: Readonly<NavbarAccountMenuProps>) {
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null)
  const close = useCallback(() => {
    setOpen(false)
  }, [])

  useDismiss(container, open, close)

  return (
    <div ref={container} className='relative hidden md:block'>
      <button
        type='button'
        onClick={() => {
          setOpen((wasOpen) => !wasOpen)
        }}
        aria-expanded={open}
        className='flex items-center gap-2 rounded-full p-1 pr-2 text-sm transition-colors hover:bg-secondary'
      >
        <UserAvatar pseudo={user.pseudo} avatarUrl={user.avatarUrl} className='size-8' />
        <span className='hidden max-w-28 truncate font-semibold lg:block'>{user.pseudo}</span>
        <Icon icon={ArrowDown01Icon} size={16} className={cn('text-muted-foreground transition-transform', open && 'rotate-180')} />
      </button>

      {open && (
        <div className='absolute right-0 top-12 w-56 overflow-hidden rounded-xl border border-border bg-popover p-1.5 shadow-2xl shadow-background/50'>
          <div className='border-b border-border px-3 py-2'>
            <p className='truncate text-sm font-semibold'>{user.pseudo}</p>
            <p className='truncate text-xs text-muted-foreground'>{user.email}</p>
          </div>
          <MenuLink to={paths.profile} icon={UserIcon} onClick={close}>
            Mon compte
          </MenuLink>
          {user.admin && (
            <MenuLink to={paths.admin} icon={Settings02Icon} onClick={close}>
              Admin
            </MenuLink>
          )}
          <button type='button' onClick={onSignOut} className={cn('w-full', MENU_ROW)}>
            <Icon icon={Logout01Icon} size={18} />
            Se déconnecter
          </button>
        </div>
      )}
    </div>
  )
}
