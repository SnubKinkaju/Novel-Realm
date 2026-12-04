/** The placeholder of a poster while its novel loads. */
export function PosterSkeleton() {
  return (
    <div className='p-2'>
      <div className='mb-3 aspect-2/3 w-full animate-pulse rounded-lg bg-secondary' />
      <div className='mb-1.5 h-3.5 w-3/4 animate-pulse rounded bg-secondary' />
      <div className='h-3 w-1/2 animate-pulse rounded bg-secondary' />
    </div>
  )
}
