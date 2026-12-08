import type { ReadingStatus } from '@/lib/api/schema'

interface ReadingStatusDisplay {
  label: string
  /** The class of the coloured dot: the only colour a status carries, its pills staying neutral (docs/design/design-system.md). */
  dot: string
}

/** How the reading status of a library entry is shown; the publication status of a novel is another thing. */
export const READING_STATUS: Record<ReadingStatus, ReadingStatusDisplay> = {
  READING: { label: 'En cours', dot: 'bg-primary' },
  PLAN_TO_READ: { label: 'À lire', dot: 'bg-chart-5' },
  COMPLETED: { label: 'Terminé', dot: 'bg-up' },
  PAUSED: { label: 'En pause', dot: 'bg-gold' },
}

/** The order of the statuses in filters and menus. */
export const READING_STATUS_ORDER: readonly ReadingStatus[] = ['READING', 'PLAN_TO_READ', 'COMPLETED', 'PAUSED']
