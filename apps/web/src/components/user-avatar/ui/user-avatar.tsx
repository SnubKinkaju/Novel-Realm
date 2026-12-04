import { useState } from 'react'
import { cn } from '@/lib/styling/class-names'
import { assetUrl } from '@/lib/media/asset-url'

const INITIALS_LENGTH = 2

interface UserAvatarProps {
  pseudo: string
  avatarUrl: string | null
  /** Size and rings, such as `size-8` or `size-24 ring-4 ring-card`. */
  className?: string
  /** The class of the initials' text, `text-xs` by default. */
  textClassName?: string
}

/**
 * The account's photo, or its initials on the accent gradient when it has none or the photo fails to load (a deleted
 * file, an expired Google address).
 */
export function UserAvatar({ pseudo, avatarUrl, className, textClassName }: Readonly<UserAvatarProps>) {
  const [broken, setBroken] = useState(false)
  const initials = pseudo.trim().slice(0, INITIALS_LENGTH).toUpperCase()

  if (avatarUrl !== null && avatarUrl !== '' && !broken) {
    return (
      <img
        src={assetUrl(avatarUrl)}
        alt=''
        onError={() => {
          setBroken(true)
        }}
        className={cn('shrink-0 rounded-full object-cover', className)}
      />
    )
  }

  return (
    <span
      aria-hidden='true'
      className={cn(
        'grid shrink-0 place-items-center rounded-full bg-linear-to-br from-primary to-primary-active font-bold text-primary-foreground',
        textClassName ?? 'text-xs',
        className,
      )}
    >
      {initials === '' ? '?' : initials}
    </span>
  )
}
