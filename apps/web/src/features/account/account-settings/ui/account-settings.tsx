import { GoogleIcon, Logout01Icon, SquareLock01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import type { UserResponse } from '@/lib/api/schema'
import { useLeaveAccount } from '../hooks/account.mutations'
import { AccountInfo } from './account-info'
import { DangerZone } from './danger-zone'
import { PasswordForm } from './password-form'

/** The Account tab: what the account is, its password, signing out, and its deletion. */
export function AccountSettings({ user }: Readonly<{ user: UserResponse }>) {
  const leave = useLeaveAccount()

  return (
    <div className='space-y-5'>
      <AccountInfo user={user} />

      <section className='rounded-2xl border border-border bg-card p-5 sm:p-7'>
        <h2 className='flex items-center gap-2 font-heading text-base font-bold'>
          <Icon icon={SquareLock01Icon} size={17} />
          Mot de passe
        </h2>
        {user.provider === 'GOOGLE' ? (
          <div className='mt-4 flex items-start gap-3 rounded-xl border border-border bg-secondary/40 p-4'>
            <Icon icon={GoogleIcon} size={18} className='mt-0.5 shrink-0 text-muted-foreground' />
            <p className='text-sm text-muted-foreground'>
              Vous vous connectez avec Google : votre mot de passe se gère directement depuis votre compte Google.
            </p>
          </div>
        ) : (
          <PasswordForm />
        )}
      </section>

      <section className='rounded-2xl border border-border bg-card p-5 sm:p-7'>
        <h2 className='flex items-center gap-2 font-heading text-base font-bold'>
          <Icon icon={Logout01Icon} size={17} />
          Session
        </h2>
        <p className='mt-0.5 text-sm text-muted-foreground'>
          Vous déconnecte de cet appareil. Vos préférences restent attachées à votre compte.
        </p>
        <Button
          variant='destructive'
          className='mt-4'
          onClick={() => {
            leave.mutate()
          }}
        >
          <Icon icon={Logout01Icon} size={16} />
          Se déconnecter
        </Button>
      </section>

      <DangerZone pseudo={user.pseudo} />
    </div>
  )
}
