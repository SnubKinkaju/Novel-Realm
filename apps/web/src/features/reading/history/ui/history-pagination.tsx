import { Button } from '@/components/primitives/button'

interface HistoryPaginationProps {
  /** The page asked for, from 0. */
  page: number
  /** The page the API answered, from 0. */
  shownPage: number
  totalPages: number
  onPageChange: (page: number) => void
}

export function HistoryPagination({ page, shownPage, totalPages, onPageChange }: Readonly<HistoryPaginationProps>) {
  return (
    <div className='mt-6 flex items-center justify-center gap-4'>
      <Button
        variant='outline'
        size='sm'
        disabled={page === 0}
        onClick={() => {
          onPageChange(page - 1)
        }}
      >
        Précédent
      </Button>
      <span className='text-sm text-muted-foreground'>
        Page {shownPage + 1} / {totalPages}
      </span>
      <Button
        variant='outline'
        size='sm'
        disabled={page >= totalPages - 1}
        onClick={() => {
          onPageChange(page + 1)
        }}
      >
        Suivant
      </Button>
    </div>
  )
}
