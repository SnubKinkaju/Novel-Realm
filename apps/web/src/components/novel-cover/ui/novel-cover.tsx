import { cn } from '@/lib/styling/class-names'

interface NovelCoverProps {
  title: string
  coverImageUrl: string | null
  className?: string | undefined
}

function BookGlyph() {
  return (
    <svg
      viewBox='0 0 24 24'
      fill='none'
      stroke='currentColor'
      strokeWidth={1.5}
      strokeLinecap='round'
      strokeLinejoin='round'
      className='size-8 text-muted-foreground'
      aria-hidden='true'
    >
      <path d='M4 19.5A2.5 2.5 0 0 1 6.5 17H20' />
      <path d='M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z' />
    </svg>
  )
}

/** The cover of a novel, in the 3:4 book ratio, or its title on a plain card when it has no cover. */
export function NovelCover({ title, coverImageUrl, className }: Readonly<NovelCoverProps>) {
  return (
    <div className={cn('aspect-3/4 w-full overflow-hidden bg-secondary', className)}>
      {coverImageUrl === null || coverImageUrl === '' ? (
        <div className='flex size-full flex-col items-center justify-center gap-3 p-4 text-center'>
          <BookGlyph />
          <span className='line-clamp-3 text-sm font-medium text-muted-foreground'>{title}</span>
        </div>
      ) : (
        <img src={coverImageUrl} alt={`Couverture de ${title}`} className='size-full object-cover' />
      )}
    </div>
  )
}
