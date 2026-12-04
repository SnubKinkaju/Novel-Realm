import { Camera01Icon, Delete02Icon, Upload01Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { useCallback, useRef, useState, type ReactNode } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { UserAvatar } from '@/components/user-avatar/ui/user-avatar'
import { useDismiss } from '@/hooks/use-dismiss'
import type { UserResponse } from '@/lib/api/schema'
import type { ProfileImages } from '../hooks/use-profile-images'
import { ImageFileInput } from './image-file-input'

interface AvatarMenuItemProps {
  icon: IconSvgElement
  onClick: () => void
  children: ReactNode
}

function AvatarMenuItem({ icon, onClick, children }: Readonly<AvatarMenuItemProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      className='flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
    >
      <Icon icon={icon} size={16} />
      {children}
    </button>
  )
}

interface AvatarEditorProps {
  user: UserResponse
  images: ProfileImages
}

/** The avatar, overlapping the banner, and its menu: import an image, or remove the current one. */
export function AvatarEditor({ user, images }: Readonly<AvatarEditorProps>) {
  const [menuOpen, setMenuOpen] = useState(false)
  const inputRef = useRef<HTMLInputElement>(null)
  const containerRef = useRef<HTMLDivElement>(null)
  const closeMenu = useCallback(() => {
    setMenuOpen(false)
  }, [])

  useDismiss(containerRef, menuOpen, closeMenu)

  return (
    <div ref={containerRef} className='relative inline-block'>
      <ImageFileInput
        inputRef={inputRef}
        onPick={(file) => {
          images.pick('avatar', file)
        }}
      />
      <UserAvatar pseudo={user.pseudo} avatarUrl={user.avatarUrl} className='size-24 ring-4 ring-card' textClassName='text-2xl' />
      {images.busy === 'avatar' && (
        <span className='absolute inset-0 grid place-items-center rounded-full bg-background/50'>
          <span className='size-6 animate-spin rounded-full border-2 border-foreground/30 border-t-foreground' />
        </span>
      )}
      <button
        type='button'
        onClick={() => {
          setMenuOpen((open) => !open)
        }}
        aria-label="Modifier l'avatar"
        aria-expanded={menuOpen}
        className='absolute -bottom-1 -right-1 grid size-8 place-items-center rounded-full border border-border bg-popover text-foreground shadow-lg transition-colors hover:bg-secondary'
      >
        <Icon icon={Camera01Icon} size={15} />
      </button>

      {menuOpen && (
        <div className='absolute left-0 top-full z-20 mt-2 w-48 overflow-hidden rounded-xl border border-border bg-popover p-1.5 shadow-2xl shadow-background/50'>
          <AvatarMenuItem
            icon={Upload01Icon}
            onClick={() => {
              closeMenu()
              inputRef.current?.click()
            }}
          >
            Importer une image
          </AvatarMenuItem>
          {user.avatarUrl !== null && user.avatarUrl !== '' && (
            <AvatarMenuItem
              icon={Delete02Icon}
              onClick={() => {
                closeMenu()
                images.remove('avatar')
              }}
            >
              Retirer l'avatar
            </AvatarMenuItem>
          )}
        </div>
      )}
    </div>
  )
}
