import { useState } from 'react'
import { cn } from '@/lib/styling/class-names'
import { SYNOPSIS_FOLD_LENGTH } from '../constants/novel-detail.constants'

/** The synopsis of a novel, folded to five lines under a fade when it is long, with a button to unfold it. */
export function NovelSynopsis({ text }: Readonly<{ text: string }>) {
  const [expanded, setExpanded] = useState(false)
  const foldable = text.length > SYNOPSIS_FOLD_LENGTH
  const folded = foldable && !expanded

  return (
    <div className='mt-8 text-left'>
      <h2 className='text-[11px] font-semibold uppercase tracking-[0.18em] text-muted-foreground'>Résumé</h2>
      <div className='relative mt-2.5'>
        <p className={cn('whitespace-pre-line text-sm leading-relaxed text-foreground/85', folded && 'line-clamp-5')}>{text}</p>
        {folded && (
          <div aria-hidden className='pointer-events-none absolute inset-x-0 bottom-0 h-12 bg-linear-to-t from-background to-transparent' />
        )}
      </div>
      {foldable && (
        <button
          type='button'
          onClick={() => {
            setExpanded((current) => !current)
          }}
          className='mt-2 text-xs font-semibold text-primary transition-colors hover:text-primary-active'
        >
          {expanded ? 'Réduire' : 'Lire la suite'}
        </button>
      )}
    </div>
  )
}
