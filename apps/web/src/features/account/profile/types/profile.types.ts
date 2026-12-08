export type ProfileTabId = 'profil' | 'citations' | 'apparence' | 'compte'

export interface ProfileTab {
  id: ProfileTabId
  label: string
}
