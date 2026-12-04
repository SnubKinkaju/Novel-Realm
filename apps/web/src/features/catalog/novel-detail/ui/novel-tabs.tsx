import { LeftToRightListBulletIcon, StarIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'
import type { NOVEL_TABS } from '../constants/novel-detail.constants'

type NovelTab = (typeof NOVEL_TABS)[number]

interface NovelTabsProps {
  tab: NovelTab
  onChange: (tab: NovelTab) => void
  reviewCount: number
}

interface TabButtonProps {
  icon: IconSvgElement
  label: string
  /** A count beside the label, left out when the figure already shows below. */
  count?: number
  active: boolean
  /** Fills the icon while active: only for closed shapes such as the star, whose drawing a fill would not blur. */
  fillIconWhenActive?: boolean
  onClick: () => void
}

/** A pill tab. Its fixed height keeps the two pills alike and well inside their track. */
function TabButton({ icon, label, count, active, fillIconWhenActive = false, onClick }: Readonly<TabButtonProps>) {
  return (
    <button
      type='button'
      role='tab'
      aria-selected={active}
      onClick={onClick}
      className={cn(
        'inline-flex h-9 select-none items-center gap-2 rounded-full px-4 text-sm font-semibold transition-colors duration-200',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-background',
        active
          ? 'bg-primary text-primary-foreground shadow-md shadow-primary/25'
          : 'text-muted-foreground hover:bg-foreground/5 hover:text-foreground',
      )}
    >
      <Icon icon={icon} size={16} strokeWidth={2} className={cn('shrink-0', active && fillIconWhenActive && 'fill-current')} />
      {label}
      {count !== undefined && (
        <span
          className={cn(
            'grid h-5 min-w-5 place-items-center rounded-full px-1.5 text-[11px] font-bold tabular-nums',
            active ? 'bg-foreground/25 text-primary-foreground' : 'bg-background/70 text-muted-foreground',
          )}
        >
          {count}
        </span>
      )}
    </button>
  )
}

/**
 * The sticky tab bar between the chapters and the reviews: with thousands of chapters, the reviews must stay within
 * reach without scrolling the whole list.
 */
export function NovelTabs({ tab, onChange, reviewCount }: Readonly<NovelTabsProps>) {
  return (
    <div className='sticky top-16 z-30 bg-background/95 backdrop-blur-sm'>
      <div className='mx-auto max-w-5xl px-4 py-3 sm:px-6'>
        <div
          role='tablist'
          aria-label='Contenu du roman'
          className='inline-flex items-center gap-1 rounded-full border border-border/70 bg-secondary/70 p-1.5'
        >
          <TabButton
            icon={LeftToRightListBulletIcon}
            label='Chapitres'
            active={tab === 'chapitres'}
            onClick={() => {
              onChange('chapitres')
            }}
          />
          <TabButton
            icon={StarIcon}
            label='Avis'
            count={reviewCount}
            fillIconWhenActive
            active={tab === 'avis'}
            onClick={() => {
              onChange('avis')
            }}
          />
        </div>
      </div>
    </div>
  )
}
