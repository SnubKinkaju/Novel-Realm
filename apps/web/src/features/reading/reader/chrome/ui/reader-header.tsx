import {
  ArrowLeft01Icon,
  CheckmarkCircle02Icon,
  Flag02Icon,
  Home09Icon,
  LeftToRightListBulletIcon,
  Settings02Icon,
} from '@hugeicons/core-free-icons'
import { Link, useNavigate } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'
import { fadedBackground, fadedForeground } from '../../screen/lib/reader-colors.helpers'
import { HeaderIconButton } from './header-icon-button'

interface ReaderHeaderProps {
  novelId: number
  novelTitle: string | null
  /** The chapter shown, once it loaded: its number, and whether the reader finished it. */
  chapter: { number: number; read: boolean } | null
  hidden: boolean
  onToggleRead: () => void
  onOpenSettings: () => void
}

// Keeps the line of the title from collapsing until the novel's title arrives.
const TITLE_PLACEHOLDER = ' '

const doNothing = () => undefined

/** The bar above the text: back to the novel, the titles, and the actions on the chapter. */
export function ReaderHeader({ novelId, novelTitle, chapter, hidden, onToggleRead, onOpenSettings }: Readonly<ReaderHeaderProps>) {
  const navigate = useNavigate()

  return (
    <header
      style={{ color: 'var(--reader-fg)', background: fadedBackground(82), borderColor: fadedForeground(12) }}
      className={cn(
        'sticky top-0 z-40 border-b backdrop-blur-md transition-transform duration-300 motion-reduce:transition-none',
        hidden && '-translate-y-full',
      )}
    >
      <div className='mx-auto flex h-14 max-w-5xl items-center gap-2 px-3 sm:gap-3 sm:px-5'>
        <Link
          to={paths.novel(novelId)}
          aria-label='Retour au roman'
          className='grid size-9 shrink-0 place-items-center rounded-full opacity-75 transition-opacity hover:opacity-100'
        >
          <Icon icon={ArrowLeft01Icon} size={20} />
        </Link>

        <div className='min-w-0 flex-1'>
          <p className='truncate text-sm font-semibold leading-tight'>{novelTitle ?? TITLE_PLACEHOLDER}</p>
          {chapter !== null && <p className='truncate text-xs leading-tight opacity-55'>Chapitre {chapter.number}</p>}
        </div>

        <div className='flex shrink-0 items-center gap-0.5'>
          <HeaderIconButton icon={Home09Icon} label='Accueil' onClick={() => void navigate(paths.home)} />
          <HeaderIconButton
            icon={LeftToRightListBulletIcon}
            label='Liste des chapitres'
            onClick={() => void navigate(paths.novel(novelId))}
          />
          {chapter !== null && (
            <HeaderIconButton
              icon={CheckmarkCircle02Icon}
              label={chapter.read ? 'Marqué comme lu' : 'Marquer comme lu'}
              pressed={chapter.read}
              onClick={onToggleRead}
            />
          )}
          <HeaderIconButton icon={Settings02Icon} label='Réglages de lecture' onClick={onOpenSettings} />
          <HeaderIconButton icon={Flag02Icon} label='Signaler (bientôt)' onClick={doNothing} />
        </div>
      </div>
    </header>
  )
}
