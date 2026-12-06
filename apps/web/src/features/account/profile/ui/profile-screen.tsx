import { useSession } from '@/modules/session'
import { AccountSettings } from '@/features/account/account-settings'
import { AppearanceSettings } from '@/features/account/appearance'
import { QuoteCollection } from '@/features/account/profile-quotes'
import { ProfileHeader } from '@/features/account/profile-header'
import { ProfileInfoForm } from '@/features/account/profile-form'
import { useProfileTab } from '../hooks/use-profile-tab'
import { ProfileTabList } from './profile-tab-list'

export function ProfileScreen() {
  const user = useSession()
  const [tab, setTab] = useProfileTab()

  if (user === null) return null

  return (
    <div className='mx-auto max-w-4xl px-4 py-8 sm:px-6 sm:py-10'>
      <h1 className='sr-only'>Mon profil</h1>

      <ProfileHeader user={user} />

      <ProfileTabList
        current={tab}
        onSelect={(next) => {
          void setTab(next)
        }}
      />

      <div role='tabpanel' id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} className='mt-5'>
        {tab === 'profil' && <ProfileInfoForm user={user} />}
        {tab === 'citations' && <QuoteCollection />}
        {tab === 'apparence' && <AppearanceSettings />}
        {tab === 'compte' && <AccountSettings user={user} />}
      </div>
    </div>
  )
}
