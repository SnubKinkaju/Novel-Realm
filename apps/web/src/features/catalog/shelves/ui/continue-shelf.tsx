import { Clock01Icon, PlayIcon } from '@hugeicons/core-free-icons'
import { useMemo } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import { Reveal } from '@/components/reveal/ui/reveal'
import { SectionHeader } from '@/components/section-header/ui/section-header'
import { Shelf } from '@/components/shelf/ui/shelf'
import type { components } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'
import { CONTINUE_ITEM_CLASS, CONTINUE_LIMIT } from '../constants/shelves.constants'
import { latestPerNovel } from '../lib/continue-reading.helpers'

type HistoryEntry = components['schemas']['HistoryEntryResponse']

const FULL_PERCENT = 100
// A chapter barely started still shows a sliver of progress.
const MIN_SHOWN_PERCENT = 6

/** A chapter to resume: the novel, the chapter, and how far into it the reader got. It opens the reader there. */
function ContinueCard({ entry }: Readonly<{ entry: HistoryEntry }>) {
  const progress = entry.read ? FULL_PERCENT : Math.max(MIN_SHOWN_PERCENT, entry.scrollPosition)

  return (
    <Link
      to={paths.chapter(entry.novelId, entry.chapterId)}
      aria-label={`Reprendre ${entry.novelTitle}, chapitre ${String(entry.chapterNumber)}`}
      className='group flex items-center gap-3 rounded-xl bg-card p-3 ring-1 ring-foreground/5 transition-colors hover:bg-surface-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/60'
    >
      <div className='w-12 shrink-0 overflow-hidden rounded-md shadow-md shadow-background/40'>
        <NovelCover title={entry.novelTitle} coverImageUrl={entry.novelCoverImageUrl} className='aspect-3/4' />
      </div>

      <div className='min-w-0 flex-1'>
        <p className='line-clamp-1 text-sm font-semibold text-foreground'>{entry.novelTitle}</p>
        <p className='line-clamp-1 text-xs text-muted-foreground'>
          Ch. {entry.chapterNumber} · {entry.chapterTitle}
        </p>
        <div
          className='mt-2 h-1 w-full overflow-hidden rounded-full bg-foreground/10'
          role='progressbar'
          aria-valuenow={progress}
          aria-valuemin={0}
          aria-valuemax={FULL_PERCENT}
          aria-label={`Progression : ${String(progress)}%`}
        >
          <div className='h-full rounded-full bg-primary' style={{ width: `${String(progress)}%` }} />
        </div>
      </div>

      <span className='grid size-9 shrink-0 place-items-center rounded-full bg-primary text-primary-foreground opacity-0 shadow-lg shadow-primary/30 transition-all group-hover:opacity-100'>
        <Icon icon={PlayIcon} size={16} strokeWidth={2.5} />
      </span>
    </Link>
  )
}

/** The shelf to resume reading: the last chapter opened of each novel, hidden until the history holds one. */
export function ContinueShelf({ history }: Readonly<{ history: readonly HistoryEntry[] | undefined }>) {
  const resumable = useMemo(() => latestPerNovel(history ?? [], CONTINUE_LIMIT), [history])

  if (resumable.length === 0) return null

  return (
    <Reveal>
      <section>
        <SectionHeader title='Reprendre la lecture' icon={Clock01Icon} action={{ label: 'Historique', to: paths.history }} />
        <Shelf
          itemClassName={CONTINUE_ITEM_CLASS}
          items={resumable.map((entry) => (
            <ContinueCard key={entry.chapterId} entry={entry} />
          ))}
        />
      </section>
    </Reveal>
  )
}
