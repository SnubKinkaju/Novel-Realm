import { ArrowLeft01Icon, QuillWrite01Icon } from '@hugeicons/core-free-icons'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import type { NovelDetail } from '@/lib/novels/novel.types'
import { paths } from '@/lib/routing/paths.constants'
import { ShelvingMenu } from '@/modules/shelving'
import { GenreLinks, NovelHeroMeta } from './novel-hero-meta'
import { NovelHeroProgress } from './novel-hero-progress'
import { NovelSynopsis } from './novel-synopsis'

interface NovelHeroProps {
  novel: NovelDetail
  /** The number of chapters, once the table of contents is loaded. */
  chapterCount: number | undefined
  readCount: number
  /** Where the resume link leads, or null for a novel without chapters. */
  resumeTo: string | null
  finishedTo: string | null
  resumeLabel: string
}

const hasCover = (cover: string | null): cover is string => cover !== null && cover !== ''

/** The blurred cover tints the whole head of the page; a novel without a cover gets a glow of the accent instead. */
function AmbientBackdrop({ cover }: Readonly<{ cover: string | null }>) {
  return (
    <div aria-hidden className='pointer-events-none absolute inset-0 -z-10'>
      {hasCover(cover) ? (
        // It overflows on purpose: the edges the blur washes out fall outside the frame, and only the colour stays.
        <img
          src={cover}
          alt=''
          className='absolute -top-1/4 left-1/2 h-[160%] w-[140%] max-w-none -translate-x-1/2 object-cover opacity-55 blur-[80px] saturate-200'
        />
      ) : (
        <div className='absolute -right-24 -top-32 size-96 rounded-full bg-primary/20 blur-3xl' />
      )}
      <div className='absolute inset-0 bg-linear-to-b from-background/30 via-background/70 to-background' />
      <div className='absolute inset-0 bg-linear-to-r from-background/55 via-transparent to-background/55' />
    </div>
  )
}

/** The cover on its own glow, and its reflection as if it stood on glass. */
function CoverStage({ title, cover }: Readonly<{ title: string; cover: string | null }>) {
  return (
    <div className='relative shrink-0'>
      {hasCover(cover) && (
        <div
          aria-hidden
          className='absolute -inset-6 -z-10 rounded-[2rem] bg-cover bg-center opacity-60 blur-3xl saturate-200'
          style={{ backgroundImage: `url(${cover})` }}
        />
      )}

      <NovelCover
        title={title}
        coverImageUrl={cover}
        className='w-44 rounded-2xl shadow-2xl shadow-background/70 ring-1 ring-foreground/15 sm:w-56'
      />

      {hasCover(cover) && (
        <div aria-hidden className='mask-reflect absolute inset-x-0 top-full h-20 overflow-hidden rounded-b-2xl'>
          <img src={cover} alt='' className='aspect-3/4 w-full -scale-y-100 object-cover blur-[1px]' />
        </div>
      )}
    </div>
  )
}

/**
 * The head of a novel's page, full width: the cover over its own reflection, and beside it the novel's identity, the way
 * back into the reading with its progress, and the synopsis.
 */
export function NovelHero({ novel, chapterCount, readCount, resumeTo, resumeLabel, finishedTo }: Readonly<NovelHeroProps>) {
  return (
    <header className='relative isolate overflow-hidden'>
      <AmbientBackdrop cover={novel.coverImageUrl} />

      <div className='mx-auto max-w-5xl px-4 pb-12 pt-6 sm:px-6 sm:pb-16'>
        <Link
          to={paths.library}
          className='inline-flex items-center gap-1.5 rounded-full py-1 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground'
        >
          <Icon icon={ArrowLeft01Icon} size={16} />
          Bibliothèque
        </Link>

        <div className='mt-8 flex flex-col items-center gap-8 sm:flex-row sm:items-start sm:gap-10'>
          <CoverStage title={novel.title} cover={novel.coverImageUrl} />

          <div className='min-w-0 flex-1 text-center sm:text-left'>
            <NovelHeroMeta novel={novel} chapterCount={chapterCount} />

            <h1 className='mt-3 font-heading text-4xl font-extrabold leading-[1.05] tracking-tight sm:text-5xl lg:text-6xl'>
              {novel.title}
            </h1>

            <p className='mt-3 inline-flex items-center gap-1.5 text-sm text-muted-foreground'>
              <Icon icon={QuillWrite01Icon} size={14} />
              par <span className='font-semibold text-foreground/90'>{novel.author}</span>
            </p>

            <GenreLinks genres={novel.genres} />

            <ShelvingMenu novelId={novel.id} labelled />
            {resumeTo !== null && (
              <NovelHeroProgress resumeTo={resumeTo} resumeLabel={resumeLabel} readCount={readCount} total={chapterCount ?? 0} />
            )}

            {finishedTo !== null && (
              <Link className='mt-3 inline-block text-sm text-primary hover:underline' to={finishedTo}>
                Dernier chapitre terminé
              </Link>
            )}

            <NovelSynopsis text={novel.description} />
          </div>
        </div>
      </div>
    </header>
  )
}
