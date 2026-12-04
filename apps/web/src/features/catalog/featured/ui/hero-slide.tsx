import { BookOpen01Icon, PlayIcon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { NOVEL_STATUS_LABELS } from '@/lib/novels/novel-status.constants'
import type { Novel } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'

const hasCover = (cover: string | null): cover is string => cover !== null && cover !== ''

function SlideBackdrop({ cover }: Readonly<{ cover: string | null }>) {
  return (
    <>
      {hasCover(cover) ? (
        <img src={cover} alt='' aria-hidden='true' className='absolute inset-0 size-full scale-110 object-cover opacity-40 blur-2xl' />
      ) : (
        <div className='absolute inset-0 bg-linear-to-br from-primary/25 via-background to-background' />
      )}
      <div className='absolute inset-0 bg-linear-to-r from-background via-background/85 to-background/20' />
      <div className='absolute inset-0 bg-linear-to-t from-background via-transparent to-transparent' />
    </>
  )
}

/** One featured novel: its blurred cover as a backdrop, its identity, and the ways into it. */
export function HeroSlide({ novel }: Readonly<{ novel: Novel }>) {
  const cover = novel.coverImageUrl

  return (
    <div className='relative h-90 overflow-hidden bg-card sm:h-105'>
      <SlideBackdrop cover={cover} />

      <div className='relative flex h-full items-center'>
        <div className='max-w-xl space-y-4 px-6 sm:px-10'>
          <div className='flex flex-wrap items-center gap-2'>
            <span className='rounded-full bg-primary/15 px-2.5 py-1 text-[11px] font-semibold uppercase tracking-wider text-primary ring-1 ring-primary/25'>
              À la une
            </span>
            <span className='rounded-full bg-foreground/10 px-2.5 py-1 text-[11px] font-semibold uppercase tracking-wider text-foreground/80'>
              {NOVEL_STATUS_LABELS[novel.status]}
            </span>
          </div>

          <h2 className='font-heading text-3xl font-extrabold leading-tight tracking-tight text-foreground drop-shadow sm:text-5xl'>
            {novel.title}
          </h2>

          <p className='text-sm text-foreground/70'>par {novel.author}</p>

          <p className='line-clamp-2 max-w-md text-sm leading-relaxed text-foreground/75 sm:line-clamp-3'>{novel.description}</p>

          <div className='flex flex-wrap gap-3 pt-1'>
            <Button asChild size='lg' className='rounded-full px-6 font-semibold'>
              <Link to={paths.novel(novel.id)}>
                <Icon icon={PlayIcon} size={18} strokeWidth={2.5} />
                Lire
              </Link>
            </Button>
            <Button asChild size='lg' variant='secondary' className='rounded-full px-5 font-semibold'>
              <Link to={paths.novel(novel.id)}>
                <Icon icon={BookOpen01Icon} size={18} />
                Détails
              </Link>
            </Button>
          </div>
        </div>
      </div>

      {hasCover(cover) && (
        <img
          src={cover}
          alt={`Couverture de ${novel.title}`}
          className='absolute right-10 top-1/2 hidden aspect-2/3 w-44 -translate-y-1/2 rounded-xl object-cover shadow-2xl ring-1 ring-foreground/10 lg:block'
        />
      )}
    </div>
  )
}
