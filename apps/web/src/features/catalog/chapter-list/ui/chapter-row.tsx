import { ArrowDown01Icon, Bookmark02Icon, CheckmarkCircle02Icon, CheckmarkSquare01Icon, SquareIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import type { Chapter } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'
import type { ChapterActions } from '../types/chapter-list.types'

interface ChapterMarks {
  chapter: Chapter
  isRead: boolean
  isFavorite: boolean
}

interface ChapterRowProps extends ChapterMarks, Pick<ChapterActions, 'onToggleRead' | 'onToggleFavorite'> {
  novelId: number
}

interface SelectableChapterRowProps extends ChapterMarks {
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

/** A chapter of the list: its title opens the reader, and it is marked favourite or read in place. */
export function ChapterRow({ novelId, chapter, isRead, isFavorite, onToggleRead, onToggleFavorite }: Readonly<ChapterRowProps>) {
  return (
    <li className='group flex items-center gap-2 px-3 py-2 text-sm transition-colors hover:bg-secondary/40'>
      <Link to={paths.chapter(novelId, chapter.id)} className='flex min-w-0 flex-1 items-baseline gap-3'>
        <span className='w-10 shrink-0 tabular-nums text-muted-foreground'>{chapter.chapterNumber}</span>
        <span className={cn('truncate', isRead && 'text-muted-foreground')}>{chapter.title}</span>
      </Link>

      <div className='flex shrink-0 items-center gap-0.5'>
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
  isRead,
  isFavorite,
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
        <span className='w-10 shrink-0 tabular-nums text-muted-foreground'>{chapter.chapterNumber}</span>
        <span className={cn('truncate', isRead && 'text-muted-foreground')}>{chapter.title}</span>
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
