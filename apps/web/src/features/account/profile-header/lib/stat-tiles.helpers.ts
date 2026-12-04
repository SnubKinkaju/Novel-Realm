import { BookOpen01Icon, Bookmark02Icon, Bookshelf01Icon, Calendar03Icon, CheckmarkBadge01Icon, FireIcon } from '@hugeicons/core-free-icons'
import type { UserStatsResponse } from '@/lib/api/schema'
import type { StatTile } from '../types/profile-header.types'

function days(count: number): string {
  return count > 1 ? 'jours' : 'jour'
}

/** The six tiles of the statistics strip, in the order they show. */
export function statTilesOf(stats: UserStatsResponse): StatTile[] {
  return [
    { icon: BookOpen01Icon, label: 'Chapitres lus', value: String(stats.chaptersRead) },
    { icon: Bookshelf01Icon, label: 'Romans suivis', value: String(stats.novelsFollowed) },
    { icon: CheckmarkBadge01Icon, label: 'Terminés', value: String(stats.novelsCompleted) },
    { icon: Bookmark02Icon, label: 'Favoris', value: String(stats.chaptersFavorited) },
    { icon: Calendar03Icon, label: 'Jours de lecture', value: String(stats.readingDays) },
    {
      icon: FireIcon,
      label: 'Série en cours',
      value: `${String(stats.currentStreak)} j`,
      title: `Record : ${String(stats.longestStreak)} ${days(stats.longestStreak)} d'affilée`,
    },
  ]
}
