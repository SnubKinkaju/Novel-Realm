import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { AsyncRegion } from '@/components/async-region/ui/async-region'
import { RegionError } from '@/components/async-region/ui/region-error'
import { Button } from '@/components/primitives/button'
import { quotePageQuery } from '../hooks/quotes.queries'

export function QuoteCollection() {
  const [page, setPage] = useState(0)
  const quotes = useQuery(quotePageQuery(page))

  return (
    <AsyncRegion
      read={quotes}
      pending={<p>Chargement des citations…</p>}
      failed={() => <RegionError message='Impossible de charger vos citations.' onRetry={() => void quotes.refetch()} />}
      isEmpty={(result) => result.totalElements === 0}
      empty={<p className='text-muted-foreground'>Vous n’avez pas encore de citation.</p>}
    >
      {(result) => (
        <>
          <ul className='space-y-4'>
            {result.content.map((quote) => (
              <li key={quote.id}>
                <figure className='rounded-xl border border-border bg-card p-5'>
                  <blockquote className='whitespace-pre-wrap break-words border-l-2 border-primary pl-4 font-serif text-lg'>
                    {quote.quotedText}
                  </blockquote>
                  <figcaption className='mt-3 text-sm text-muted-foreground'>
                    {quote.novelTitle} · Chapitre {quote.chapterNumber}
                    {quote.chapterTitle.trim() === '' ? null : ` · ${quote.chapterTitle}`}
                  </figcaption>
                </figure>
              </li>
            ))}
          </ul>
          {result.totalPages > 1 && (
            <nav aria-label='Pages de citations' className='mt-5 flex items-center justify-center gap-3'>
              <Button
                variant='outline'
                disabled={page === 0}
                onClick={() => {
                  setPage(page - 1)
                }}
              >
                Précédent
              </Button>
              <span>
                {result.page + 1} / {result.totalPages}
              </span>
              <Button
                variant='outline'
                disabled={page + 1 >= result.totalPages}
                onClick={() => {
                  setPage(page + 1)
                }}
              >
                Suivant
              </Button>
            </nav>
          )}
        </>
      )}
    </AsyncRegion>
  )
}
