import type { NovelStatus } from './novel.types'

/** The label of a novel's publication status, as every card and filter shows it. */
export const NOVEL_STATUS_LABELS: Readonly<Record<NovelStatus, string>> = {
  ONGOING: 'En cours',
  COMPLETED: 'Terminé',
}
