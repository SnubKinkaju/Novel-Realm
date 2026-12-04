import { AsyncRegion, type RegionRead } from '@/components/async-region/ui/async-region'
import type { Novel } from '@/lib/novels/novel.types'
import { FEATURED_COUNT } from '../constants/featured.constants'
import { HeroCarousel } from './hero-carousel'

/**
 * The banner at the top of the home: the latest novels, a skeleton while they load, and nothing when they failed,
 * since the explorer below already reports it.
 */
export function FeaturedBanner({ latest }: Readonly<{ latest: RegionRead<Novel[]> }>) {
  return (
    <AsyncRegion read={latest} pending={<div className='h-90 w-full animate-pulse rounded-2xl bg-card sm:h-105' />}>
      {(novels) => <HeroCarousel novels={novels.slice(0, FEATURED_COUNT)} />}
    </AsyncRegion>
  )
}
