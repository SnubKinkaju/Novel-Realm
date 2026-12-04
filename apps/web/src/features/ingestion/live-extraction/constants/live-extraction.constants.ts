/** What the steps of an import are called on the page, by the phase the API reports. */
export const PHASE_LABELS: Readonly<Record<string, string>> = {
  'fetching-detail': 'Lecture des métadonnées',
  'listing-chapters': 'Liste des chapitres',
  downloading: 'Téléchargement des chapitres',
  finishing: 'Finalisation',
}

/** How often the elapsed time of the running import moves on, without reading the API again. */
export const CLOCK_TICK_MS = 1_000
