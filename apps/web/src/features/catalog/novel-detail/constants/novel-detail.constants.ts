/** The tabs under the head of a novel's page, by their value in the URL (`?tab=avis`). */
export const NOVEL_TABS = ['chapitres', 'avis'] as const

/** Past this length the synopsis folds to five lines: below it, folding saves nothing. */
export const SYNOPSIS_FOLD_LENGTH = 420
