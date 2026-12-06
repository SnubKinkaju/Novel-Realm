import { ArrowLeft01Icon, ArrowRight01Icon } from '@hugeicons/core-free-icons'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { paths } from '@/lib/routing/paths.constants'
import { cn } from '@/lib/styling/class-names'
import { fadedForeground } from '../../screen/lib/reader-colors.helpers'

interface ChapterNavProps {
  onFinish: () => void
  novelId: number
  previousId: number | null
  nextId: number | null
}

const NAV_BUTTON = 'inline-flex items-center gap-1.5 rounded-full px-3.5 py-2 text-sm font-medium'

/** A link to a neighbouring chapter, or a faded label at either end of the novel. */
function NavLink({ to, children }: Readonly<{ to: string | null; children: ReactNode }>) {
  if (to === null) {
    return (
      <span className={cn(NAV_BUTTON, 'opacity-30')} style={{ color: 'var(--reader-fg)' }} aria-disabled>
        {children}
      </span>
    )
  }

  return (
    <Link to={to} className={cn(NAV_BUTTON, 'opacity-80 transition-opacity hover:opacity-100')} style={{ color: 'var(--reader-fg)' }}>
      {children}
    </Link>
  )
}

/** The way to the previous and the next chapter, under the text. */
export function ChapterNav({ novelId, previousId, nextId, onFinish }: Readonly<ChapterNavProps>) {
  return (
    <nav className='my-8 flex items-center justify-between gap-3 border-y py-3' style={{ borderColor: fadedForeground(12) }}>
      <NavLink to={previousId === null ? null : paths.chapter(novelId, previousId)}>
        <Icon icon={ArrowLeft01Icon} size={16} />
        Précédent
      </NavLink>
      {nextId === null ? (
        <button type='button' onClick={onFinish} className={NAV_BUTTON}>
          Terminer le chapitre
        </button>
      ) : (
        <Link to={paths.chapter(novelId, nextId)} onClick={onFinish} className={NAV_BUTTON}>
          Suivant
          <Icon icon={ArrowRight01Icon} size={16} />
        </Link>
      )}
    </nav>
  )
}
