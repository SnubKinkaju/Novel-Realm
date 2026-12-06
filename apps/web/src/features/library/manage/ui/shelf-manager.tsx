import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type RefObject, useRef, useState } from 'react'
import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'
import { call } from '@/lib/api/api.call'
import { under } from '@/lib/api/api.query'
import type { ShelfRowResponse, ShelfSummaryResponse } from '@/lib/api/schema'

interface ShelfMove {
  isPending: boolean
  mutate: (target: { id: number; target: number }) => void
}

interface ManagerProps {
  summary: ShelfSummaryResponse
  onClose: () => void
  onCreate: () => void
  onRename: (shelf: ShelfRowResponse) => void
  onDelete: (shelf: ShelfRowResponse) => void
}

interface ShelfRowProps {
  shelf: ShelfRowResponse
  index: number
  shelves: ShelfRowResponse[]
  dragged: number | null
  setDragged: (id: number | null) => void
  handles: RefObject<Map<number, HTMLButtonElement>>
  move: ShelfMove
  onRename: (shelf: ShelfRowResponse) => void
  onDelete: (shelf: ShelfRowResponse) => void
}

function ShelfRow({ shelf, index, shelves, dragged, setDragged, handles, move, onRename, onDelete }: Readonly<ShelfRowProps>) {
  return (
    <div className='flex flex-wrap items-center gap-2' role='group'>
      <button
        type='button'
        draggable={!move.isPending}
        ref={(element) => {
          if (element) handles.current.set(shelf.id, element)
          else handles.current.delete(shelf.id)
        }}
        onDragEnd={() => {
          setDragged(null)
        }}
        onDragStart={() => {
          setDragged(shelf.id)
        }}
        onDragOver={(event) => {
          event.preventDefault()
        }}
        onDrop={() => {
          if (dragged !== null && !move.isPending && shelves.some((row) => row.id === dragged)) {
            move.mutate({ id: dragged, target: index })
          }

          setDragged(null)
        }}
        className='min-w-24 flex-1'
      >
        {shelf.name} ({shelf.count})
      </button>
      <button
        disabled={move.isPending || index === 0}
        aria-label={'Monter ' + shelf.name}
        onClick={() => {
          move.mutate({ id: shelf.id, target: index - 1 })
        }}
      >
        Monter
      </button>
      <button
        disabled={move.isPending || index === shelves.length - 1}
        aria-label={'Descendre ' + shelf.name}
        onClick={() => {
          move.mutate({ id: shelf.id, target: index + 1 })
        }}
      >
        Descendre
      </button>
      <button
        onClick={() => {
          onRename(shelf)
        }}
      >
        Renommer
      </button>
      <button
        onClick={() => {
          onDelete(shelf)
        }}
      >
        Supprimer
      </button>
    </div>
  )
}

export function ShelfManager({ summary, onClose, onCreate, onRename, onDelete }: Readonly<ManagerProps>) {
  const client = useQueryClient()
  const [dragged, setDragged] = useState<number | null>(null)
  const handles = useRef(new Map<number, HTMLButtonElement>())

  const move = useMutation({
    mutationFn: ({ id, target }: { id: number; target: number }) => {
      const ids = summary.categories.map((shelf) => shelf.id)

      ids.splice(ids.indexOf(id), 1)
      ids.splice(target, 0, id)

      return call('put', '/api/categories/order', { body: { categoryIds: ids, expectedShelfVersion: summary.shelfVersion } })
    },
    onSettled: async (_result, _error, { id }) => {
      await client.invalidateQueries(under('/api/categories'))
      handles.current.get(id)?.focus()
    },
  })

  return (
    <Modal open onClose={onClose} title='Gérer les étagères'>
      <div className='grid gap-3'>
        {summary.categories.map((shelf, index) => (
          <ShelfRow
            key={shelf.id}
            shelf={shelf}
            index={index}
            shelves={summary.categories}
            dragged={dragged}
            setDragged={setDragged}
            handles={handles}
            move={move}
            onRename={onRename}
            onDelete={onDelete}
          />
        ))}
        {move.error && <p role='alert'>{move.error.message}</p>}
        <Button onClick={onCreate}>Nouvelle étagère</Button>
      </div>
    </Modal>
  )
}
