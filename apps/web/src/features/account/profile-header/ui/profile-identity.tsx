import { Calendar03Icon, GoogleIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import type { UserResponse } from '@/lib/api/schema'
import { formatMonthAndYear } from '@/lib/dates/calendar-dates'

/** The pseudo, the Google badge of an account that signs in with Google, and how long the reader has been a member. */
export function ProfileIdentity({ user }: Readonly<{ user: UserResponse }>) {
  return (
    <div className='mt-3 min-w-0'>
      <h1 className='truncate font-heading text-2xl font-bold tracking-tight'>{user.pseudo}</h1>
      <div className='mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground'>
        {user.provider === 'GOOGLE' && (
          <span className='inline-flex items-center gap-1.5 rounded-full border border-border px-2 py-0.5 font-medium'>
            <Icon icon={GoogleIcon} size={12} />
            Compte Google
          </span>
        )}
        <span className='inline-flex items-center gap-1.5'>
          <Icon icon={Calendar03Icon} size={13} />
          Membre depuis {formatMonthAndYear(user.createdAt)}
        </span>
      </div>
    </div>
  )
}
