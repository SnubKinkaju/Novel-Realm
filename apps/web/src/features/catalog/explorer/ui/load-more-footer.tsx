import { ArrowDown01Icon, Loading03Icon } from '@hugeicons/core-free-icons'
import { RegionError } from '@/components/async-region/ui/region-error'
import { Icon } from '@/components/icon/ui/icon'
import { useLoadMoreSentinel } from '../hooks/use-load-more-sentinel'

interface LoadMoreFooterProps {
  hasMore: boolean
  loadingMore: boolean
  /** The failure of the last next page: the novels shown stay, and a retry is offered. */
  pagingError: Error | null
  loadMore: () => void
}

/**
 * The end of the explorer's results: the infinite-scrolling sentinel, disarmed while a failed page waits for a retry,
 * then the retry, or the load-more button kept as the accessible way to the next page.
 */
export function LoadMoreFooter({ hasMore, loadingMore, pagingError, loadMore }: Readonly<LoadMoreFooterProps>) {
  const sentinelRef = useLoadMoreSentinel({ armed: hasMore && pagingError === null, loading: loadingMore, loadMore })

  return (
    <>
      <div ref={sentinelRef} aria-hidden className='h-px' />

      {pagingError !== null && (
        <div className='mt-8'>
          <RegionError message={`Impossible de charger la suite : ${pagingError.message}`} onRetry={loadMore} />
        </div>
      )}
      {pagingError === null && hasMore && (
        <div className='mt-8 flex justify-center'>
          <button
            type='button'
            onClick={loadMore}
            disabled={loadingMore}
            className='inline-flex items-center gap-2 rounded-full border border-border bg-secondary px-5 py-2.5 text-sm font-semibold text-foreground transition-colors hover:bg-accent disabled:opacity-60'
          >
            <Icon
              icon={loadingMore ? Loading03Icon : ArrowDown01Icon}
              size={17}
              strokeWidth={2.2}
              className={loadingMore ? 'animate-spin' : undefined}
            />
            {loadingMore ? 'Chargement…' : 'Charger plus'}
          </button>
        </div>
      )}
    </>
  )
}
