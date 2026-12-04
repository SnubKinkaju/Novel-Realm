import { Mail01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import type { UserResponse } from '@/lib/api/schema'
import { formatLongDate } from '@/lib/dates/calendar-dates'

interface InfoRowProps {
  label: string
  value: string
  hint?: string
}

function InfoRow({ label, value, hint }: Readonly<InfoRowProps>) {
  return (
    <div className='flex items-center justify-between gap-4 py-3 first:pt-0 last:pb-0'>
      <dt className='text-muted-foreground'>{label}</dt>
      <dd className='flex items-baseline gap-2 truncate text-right'>
        <span className='truncate font-medium'>{value}</span>
        {hint !== undefined && <span className='shrink-0 text-xs text-muted-foreground'>{hint}</span>}
      </dd>
    </div>
  )
}

/** What the account is: its address, how it signs in, and since when. None of it can be changed here. */
export function AccountInfo({ user }: Readonly<{ user: UserResponse }>) {
  return (
    <section className='rounded-2xl border border-border bg-card p-5 sm:p-7'>
      <h2 className='flex items-center gap-2 font-heading text-base font-bold'>
        <Icon icon={Mail01Icon} size={17} />
        Informations du compte
      </h2>
      <dl className='mt-4 divide-y divide-border text-sm'>
        <InfoRow label='Adresse e-mail' value={user.email ?? ''} hint='Non modifiable' />
        <InfoRow label='Type de compte' value={user.provider === 'GOOGLE' ? 'Compte Google' : 'Compte local'} />
        <InfoRow label='Membre depuis' value={formatLongDate(user.createdAt)} />
      </dl>
    </section>
  )
}
