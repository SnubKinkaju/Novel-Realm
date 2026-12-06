import { Link } from 'react-router'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import { Button } from '@/components/primitives/button'
import type { HistoryEntryResponse } from '@/lib/api/schema'
import { formatDateAndTime } from '@/lib/dates/calendar-dates'
import { paths } from '@/lib/routing/paths.constants'

interface HistoryRowProps {
  entry: HistoryEntryResponse
  onClearNovel: () => void
}

function TrashIcon() {
  return (
    <svg
      viewBox='0 0 24 24'
      fill='none'
      stroke='currentColor'
      strokeWidth={2}
      strokeLinecap='round'
      strokeLinejoin='round'
      className='size-4'
      aria-hidden='true'
    >
      <path d='M3 6h18' />
      <path d='M8 6V4a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2' />
      <path d='M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6' />
    </svg>
  )
}

/** Read once finished, otherwise where the reader stopped. */
function StatusBadge({ read, position }: Readonly<{ read: boolean; position: number }>) {
  if (read) {
    return <span className='hidden shrink-0 rounded-full bg-primary/10 px-2.5 py-0.5 text-xs font-medium text-primary sm:inline'>Lu</span>
  }

  return (
    <span className='hidden shrink-0 rounded-full bg-secondary px-2.5 py-0.5 text-xs font-medium text-muted-foreground sm:inline'>
      à {position}%
    </span>
  )
}

/** One chapter of the history: its novel, when it was opened, how far it was read, and a way back into it. */
export function HistoryRow({ entry, onClearNovel }: Readonly<HistoryRowProps>) {
  return (
    <li className='flex items-center gap-4 px-4 py-3'>
      <Link to={paths.novel(entry.novelId)} className='w-10 shrink-0'>
        <NovelCover title={entry.novelTitle} coverImageUrl={entry.novelCoverImageUrl} className='rounded' />
      </Link>

      <div className='min-w-0 flex-1'>
        <Link to={paths.novel(entry.novelId)} className='block truncate font-medium hover:underline'>
          {entry.novelTitle}
        </Link>
        <p className='truncate text-sm text-muted-foreground'>
          Ch. {entry.chapterNumber}
          {entry.chapterTitle.trim() === '' ? null : ` — ${entry.chapterTitle}`}
        </p>
        <p className='mt-0.5 text-xs text-muted-foreground'>{formatDateAndTime(entry.readAt)}</p>
      </div>

      <StatusBadge read={entry.read} position={entry.scrollPosition} />

      <Button asChild size='sm' variant='secondary'>
        <Link to={paths.chapter(entry.novelId, entry.chapterId)}>Reprendre</Link>
      </Button>

      <Button
        size='icon-sm'
        variant='ghost'
        aria-label={`Vider l'historique de ${entry.novelTitle}`}
        title="Vider l'historique de ce roman"
        onClick={onClearNovel}
        className='text-muted-foreground hover:text-destructive'
      >
        <TrashIcon />
      </Button>
    </li>
  )
}
