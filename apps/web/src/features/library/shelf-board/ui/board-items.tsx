import { PosterCard } from '@/components/poster-card/ui/poster-card'
import { Reveal } from '@/components/reveal/ui/reveal'
import type { ViewMode } from '@/components/view-toggle/ui/view-toggle'
import { ShelvablePoster } from '@/modules/shelving'
import { GRID_CLASS } from '../constants/shelf-board.constants'
import type { ShelfItem } from '../types/shelf-board.types'
import { LibraryRow } from './library-row'

interface BoardItemsProps {
  items: readonly ShelfItem[]
  view: ViewMode
  remainingByNovel: ReadonlyMap<number, number>
}

/** The novels of the board, as posters in a grid or as rows in a list. */
export function BoardItems({ items, view, remainingByNovel }: Readonly<BoardItemsProps>) {
  if (view === 'list') {
    return (
      <Reveal>
        <div className='flex flex-col gap-2'>
          {items.map((item) => (
            <LibraryRow key={item.novel.id} item={item} remaining={remainingByNovel.get(item.novel.id)} />
          ))}
        </div>
      </Reveal>
    )
  }

  return (
    <Reveal>
      <div className={GRID_CLASS}>
        {items.map(({ novel }) => (
          <ShelvablePoster key={novel.id} novelId={novel.id}>
            <PosterCard novel={novel} remaining={remainingByNovel.get(novel.id)} />
          </ShelvablePoster>
        ))}
      </div>
    </Reveal>
  )
}
