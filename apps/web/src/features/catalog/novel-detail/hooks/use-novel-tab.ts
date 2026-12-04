import { parseAsStringLiteral, useQueryState } from 'nuqs'
import { NOVEL_TABS } from '../constants/novel-detail.constants'

const TAB_PARSER = parseAsStringLiteral(NOVEL_TABS).withDefault('chapitres').withOptions({ history: 'replace' })

/** The open tab of a novel's page, held in the URL so that a link shares it and going back restores it. */
export function useNovelTab() {
  return useQueryState('tab', TAB_PARSER)
}
