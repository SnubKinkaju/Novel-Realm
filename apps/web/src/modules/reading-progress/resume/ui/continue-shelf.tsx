import { Clock01Icon } from '@hugeicons/core-free-icons'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { NovelCover } from '@/components/novel-cover/ui/novel-cover'
import { SectionHeader } from '@/components/section-header/ui/section-header'
import { Shelf } from '@/components/shelf/ui/shelf'
import { readOptions } from '@/lib/api/api.query'
import type { LibraryResumeResponse, ResumeScopeType } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'

const CONTINUE_LIMIT = 6
const CONTINUE_ITEM_CLASS = 'w-60 shrink-0'

function ContinueCard({ item }: Readonly<{ item: LibraryResumeResponse }>) {
  const { novel, resume } = item
  const destination = resume.mode === 'RESUME' || resume.mode === 'START' ? resume.target : null
  const link = destination === null ? paths.novel(novel.id) : paths.chapter(novel.id, destination.chapterId)

  return (
    <Link to={link} className='flex items-center gap-3 rounded-xl border bg-card p-3 hover:bg-secondary'>
      <div className='w-12 shrink-0'>
        <NovelCover title={novel.title} coverImageUrl={novel.coverImageUrl} className='aspect-3/4 rounded' />
      </div>
      <div>
        <p className='font-semibold'>{novel.title}</p>
        <p className='text-sm text-muted-foreground'>
          {destination === null ? 'À jour' : 'Ch. ' + String(destination.chapterNumber) + ' · ' + String(destination.scrollPosition) + ' %'}
        </p>
      </div>
    </Link>
  )
}

export function ContinueShelf({ scope }: Readonly<{ scope: ResumeScopeType }>) {
  const read = useQuery(readOptions('/api/progress/resume', { query: { scope, limit: CONTINUE_LIMIT } }))

  return (
    <section>
      <SectionHeader title='Reprendre' icon={Clock01Icon} action={{ label: 'Historique', to: paths.history }} />
      {read.error && <p role='alert'>{read.error.message}</p>}
      {read.data && read.data.length > 0 && (
        <Shelf
          itemClassName={CONTINUE_ITEM_CLASS}
          items={read.data.map((item) => (
            <ContinueCard key={item.novel.id} item={item} />
          ))}
        />
      )}
    </section>
  )
}
