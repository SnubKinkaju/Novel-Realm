import {
  ArrowDown01Icon,
  Bookmark02Icon,
  CheckmarkCircle02Icon,
  CheckmarkSquare01Icon,
  SquareIcon,
  TickDouble02Icon,
} from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { formatShortDate } from '@/lib/dates/calendar-dates'
import type { Chapter } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'
import { upToLabel } from '../lib/chapter-marks.helpers'
import type { ChapterActions } from '../types/chapter-list.types'

interface RowMarks {
  numberOnly?: boolean
  chapter: Chapter
  isRead: boolean
  isFavorite: boolean
  /** The percentage of a chapter begun and not finished, as the app shows it; null otherwise. */
  startedPercent: number | null
}

interface ChapterRowProps extends RowMarks, Pick<ChapterActions, 'onToggleRead' | 'onToggleFavorite'> {
  novelId: number
  /** Marks read this chapter and every one before it in the novel, the filters aside. */
  onMarkUpTo: () => void
}

interface SelectableChapterRowProps extends RowMarks {
  isSelected: boolean
  onToggle: () => void
  /** Selects this chapter and every one shown after it. */
  onSelectFrom: () => void
}

interface RowActionProps {
  icon: IconSvgElement
  label: string
  active: boolean
  /** Fills the icon while active: for closed shapes such as the bookmark. */
  filled?: boolean
  onClick: () => void
}

/** The number and the title of a chapter, then "En cours · 42 %", the words of the app, when it is begun. */
function ChapterLabel({ chapter, isRead, startedPercent, numberOnly }: Readonly<Omit<RowMarks, 'isFavorite'>>) {
  return (
    <>
      <span className='w-10 shrink-0 tabular-nums text-muted-foreground'>{chapter.chapterNumber}</span>
      <span className={cn('truncate', isRead && 'text-muted-foreground')}>{numberOnly === true ? null : chapter.title}</span>
      <time dateTime={chapter.createdAt} className='shrink-0 text-xs text-muted-foreground' title='Date d’ajout'>
        {formatShortDate(chapter.createdAt)}
      </time>
      {startedPercent !== null && <span className='shrink-0 text-xs font-medium text-primary'>En cours · {startedPercent} %</span>}
    </>
  )
}

function RowAction({ icon, label, active, filled = false, onClick }: Readonly<RowActionProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      aria-label={label}
      aria-pressed={active}
      title={label}
      className={cn(
        'grid size-8 place-items-center rounded-md transition-colors hover:bg-secondary',
        active ? 'text-primary' : 'text-muted-foreground hover:text-foreground',
      )}
    >
      <Icon icon={icon} size={17} className={cn(filled && active && 'fill-current')} />
    </button>
  )
}

/**
 * A chapter of the list: its title opens the reader, where it stands shows beside it, and it is marked favourite or
 * read in place. Marking read up to it shows on hover or focus from `sm` up, always below.
 */
export function ChapterRow(props: Readonly<ChapterRowProps>) {
  const { novelId, numberOnly, chapter, isRead, isFavorite, startedPercent, onToggleRead, onToggleFavorite, onMarkUpTo } = props

  return (
    <li className='group flex items-center gap-2 px-3 py-2 text-sm transition-colors hover:bg-secondary/40'>
      <Link to={paths.chapter(novelId, chapter.id)} className='flex min-w-0 flex-1 items-baseline gap-3'>
        <ChapterLabel numberOnly={numberOnly === true} chapter={chapter} isRead={isRead} startedPercent={startedPercent} />
      </Link>

      <div className='flex shrink-0 items-center gap-0.5'>
        <button
          type='button'
          onClick={onMarkUpTo}
          aria-label={upToLabel(chapter.chapterNumber)}
          title={upToLabel(chapter.chapterNumber)}
          className='grid size-8 place-items-center rounded-md text-muted-foreground transition-[color,background-color,opacity] hover:bg-secondary hover:text-foreground focus-visible:opacity-100 sm:opacity-0 sm:group-hover:opacity-100'
        >
          <Icon icon={TickDouble02Icon} size={17} />
        </button>
        <RowAction
          icon={Bookmark02Icon}
          label={isFavorite ? 'Retirer des favoris' : 'Ajouter aux favoris'}
          active={isFavorite}
          filled
          onClick={() => {
            onToggleFavorite(chapter.id)
          }}
        />
        <RowAction
          icon={CheckmarkCircle02Icon}
          label={isRead ? 'Marquer non lu' : 'Marquer lu'}
          active={isRead}
          onClick={() => {
            onToggleRead(chapter.id, !isRead)
          }}
        />
      </div>
    </li>
  )
}

/** A chapter in the selection mode: the whole row toggles its box, and a button selects from it onwards. */
export function SelectableChapterRow({
  chapter,
  numberOnly,
  isRead,
  isFavorite,
  startedPercent,
  isSelected,
  onToggle,
  onSelectFrom,
}: Readonly<SelectableChapterRowProps>) {
  return (
    <li className={cn('flex items-center gap-2 px-3 py-2 text-sm', isSelected && 'bg-primary/8')}>
      <button type='button' onClick={onToggle} aria-pressed={isSelected} className='flex min-w-0 flex-1 items-center gap-3 text-left'>
        <Icon
          icon={isSelected ? CheckmarkSquare01Icon : SquareIcon}
          size={18}
          className={isSelected ? 'text-primary' : 'text-muted-foreground'}
        />
        <ChapterLabel numberOnly={numberOnly === true} chapter={chapter} isRead={isRead} startedPercent={startedPercent} />
        {isFavorite && <Icon icon={Bookmark02Icon} size={14} className='shrink-0 fill-current text-primary' />}
        {isRead && <Icon icon={CheckmarkCircle02Icon} size={14} className='shrink-0 text-primary' />}
      </button>
      <button
        type='button'
        onClick={onSelectFrom}
        title="Sélectionner à partir d'ici"
        aria-label="Sélectionner à partir d'ici"
        className='grid size-8 shrink-0 place-items-center rounded-md text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
      >
        <Icon icon={ArrowDown01Icon} size={17} />
      </button>
    </li>
  )
}
