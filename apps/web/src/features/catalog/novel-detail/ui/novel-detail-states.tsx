import { Link } from 'react-router'
import { paths } from '@/lib/routing/paths.constants'

const SKELETON = 'animate-pulse bg-secondary'
const GENRE_SKELETON_KEYS = ['first', 'second', 'third', 'fourth']

/** A novel that cannot be shown, with the way back to the library. */
export function NovelUnavailable({ message }: Readonly<{ message: string }>) {
  return (
    <div className='mx-auto max-w-5xl px-4 py-16 sm:px-6'>
      <div className='rounded-2xl border border-border bg-card p-10 text-center'>
        <p className='text-sm text-muted-foreground'>{message}</p>
        <Link to={paths.library} className='mt-4 inline-block text-sm font-semibold text-primary hover:underline'>
          Retour à la bibliothèque
        </Link>
      </div>
    </div>
  )
}

/** The head of a novel's page while the novel loads, shaped like the loaded one. */
export function NovelHeroSkeleton() {
  return (
    <div className='mx-auto max-w-5xl px-4 pb-12 pt-6 sm:px-6'>
      <div className={`h-5 w-28 rounded ${SKELETON}`} />
      <div className='mt-8 flex flex-col items-center gap-8 sm:flex-row sm:items-start sm:gap-10'>
        <div className={`aspect-3/4 w-44 shrink-0 rounded-2xl sm:w-56 ${SKELETON}`} />
        <div className='w-full flex-1 space-y-4'>
          <div className={`h-6 w-40 rounded-full ${SKELETON}`} />
          <div className={`h-12 w-3/4 rounded ${SKELETON}`} />
          <div className={`h-4 w-1/3 rounded ${SKELETON}`} />
          <div className='flex gap-1.5 pt-1'>
            {GENRE_SKELETON_KEYS.map((key) => (
              <div key={key} className={`h-6 w-20 rounded-full ${SKELETON}`} />
            ))}
          </div>
          <div className={`h-12 w-52 rounded-full ${SKELETON}`} />
          <div className='space-y-2 pt-4'>
            <div className={`h-3 w-full rounded ${SKELETON}`} />
            <div className={`h-3 w-full rounded ${SKELETON}`} />
            <div className={`h-3 w-4/5 rounded ${SKELETON}`} />
          </div>
        </div>
      </div>
    </div>
  )
}
