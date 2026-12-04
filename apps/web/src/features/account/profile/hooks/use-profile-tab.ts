import { parseAsStringLiteral, useQueryState } from 'nuqs'
import { PROFILE_TAB_IDS } from '../constants/profile-tabs.constants'

const TAB_PARSER = parseAsStringLiteral(PROFILE_TAB_IDS).withDefault('profil').withOptions({ history: 'replace' })

/** The open tab of the profile, held in the URL so that a link shares it and going back restores it. */
export function useProfileTab() {
  return useQueryState('tab', TAB_PARSER)
}
