import { cn } from '@/lib/styling/class-names'
import { PROFILE_TABS } from '../constants/profile-tabs.constants'
import type { ProfileTabId } from '../types/profile.types'

interface ProfileTabListProps {
  current: ProfileTabId
  onSelect: (tab: ProfileTabId) => void
}

export function ProfileTabList({ current, onSelect }: Readonly<ProfileTabListProps>) {
  return (
    <div role='tablist' aria-label='Sections du profil' className='mt-6 flex gap-1 overflow-x-auto border-b border-border'>
      {PROFILE_TABS.map((tab) => (
        <button
          key={tab.id}
          type='button'
          role='tab'
          id={`tab-${tab.id}`}
          aria-selected={tab.id === current}
          aria-controls={`panel-${tab.id}`}
          onClick={() => {
            onSelect(tab.id)
          }}
          className={cn(
            '-mb-px rounded-t-lg border-b-2 px-4 py-2.5 text-sm font-semibold transition-colors',
            tab.id === current ? 'border-primary text-foreground' : 'border-transparent text-muted-foreground hover:text-foreground',
          )}
        >
          {tab.label}
        </button>
      ))}
    </div>
  )
}
