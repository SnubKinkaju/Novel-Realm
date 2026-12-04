import type { IconSvgElement } from '@hugeicons/react'
import type { RegionRead } from '@/components/async-region/ui/async-region'
import { PosterCard } from '@/components/poster-card/ui/poster-card'
import { PosterSkeleton } from '@/components/poster-card/ui/poster-skeleton'
import { Reveal } from '@/components/reveal/ui/reveal'
import { SectionHeader } from '@/components/section-header/ui/section-header'
import { Shelf } from '@/components/shelf/ui/shelf'
import type { Novel } from '@/lib/novels/novel.types'
import { SHELF_ITEM_CLASS, SHELF_LIMIT, SHELF_SKELETON_COUNT } from '../constants/shelves.constants'

interface ShelfSectionProps {
  title: string
  icon: IconSvgElement
  novels: RegionRead<Novel[]>
  remainingByNovel: ReadonlyMap<number, number>
  onSeeAll: () => void
}

const SKELETON_KEYS = Array.from({ length: SHELF_SKELETON_COUNT }, (_, position) => `skeleton-${String(position)}`)

function ShelfSkeleton() {
  return (
    <div className='flex gap-0.5 overflow-hidden sm:gap-1'>
      {SKELETON_KEYS.map((key) => (
        <div key={key} className={SHELF_ITEM_CLASS}>
          <PosterSkeleton />
        </div>
      ))}
    </div>
  )
}

/**
 * A shelf of the home: a header and a carousel of posters, or its skeleton. An empty or failed shelf hides, since the
 * explorer section below reports the failure.
 */
export function ShelfSection({ title, icon, novels, remainingByNovel, onSeeAll }: Readonly<ShelfSectionProps>) {
  if (novels.error !== null || novels.data?.length === 0) return null

  return (
    <Reveal>
      <section>
        <SectionHeader title={title} icon={icon} action={{ label: 'Voir tout', onClick: onSeeAll }} />
        {novels.data === undefined ? (
          <ShelfSkeleton />
        ) : (
          <Shelf
            items={novels.data.slice(0, SHELF_LIMIT).map((novel) => (
              <PosterCard key={novel.id} novel={novel} remaining={remainingByNovel.get(novel.id)} />
            ))}
          />
        )}
      </section>
    </Reveal>
  )
}
