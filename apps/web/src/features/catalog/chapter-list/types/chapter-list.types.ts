export type SortDirection = 'asc' | 'desc'

/** What the reader can do to the chapters of the list; the owner of the progress and favourites carries it out. */
export interface ChapterActions {
  onToggleRead: (chapterId: number, read: boolean) => void
  onToggleFavorite: (chapterId: number) => void
  /** Marks several chapters read or unread at once, from the selection mode. */
  onMarkBatch: (chapterIds: number[], read: boolean) => void | Promise<void>
}
