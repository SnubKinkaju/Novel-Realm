import type { LibraryItemResponse, ShelfRowResponse } from '@/lib/api/schema'

interface NovelChoicesProps {
  items: readonly LibraryItemResponse[]
  picked: ReadonlySet<number>
  onChange: (choice: ReadonlySet<number>) => void
}

export function NovelChoices({ items, picked, onChange }: Readonly<NovelChoicesProps>) {
  const all = items.map((item) => item.novel.id)

  return (
    <>
      <button
        onClick={() => {
          onChange(new Set(all))
        }}
      >
        Sélectionner les {items.length} résultats de cette page
      </button>
      <button
        onClick={() => {
          onChange(new Set(all.filter((id) => !picked.has(id))))
        }}
      >
        Inverser sur cette page
      </button>
      <div className='max-h-60 overflow-y-auto'>
        {items.map(({ novel }) => (
          <label key={novel.id} className='flex gap-2 p-1'>
            <input
              type='checkbox'
              checked={picked.has(novel.id)}
              onChange={(event) => {
                const next = new Set(picked)

                if (event.target.checked) next.add(novel.id)
                else next.delete(novel.id)
                onChange(next)
              }}
            />
            {novel.title}
          </label>
        ))}
      </div>
    </>
  )
}

interface ShelfChoicesProps {
  selected: readonly LibraryItemResponse[]
  shelves: readonly ShelfRowResponse[]
  changes: ReadonlyMap<number, boolean>
  onChange: (changes: ReadonlyMap<number, boolean>) => void
}

export function ShelfChoices({ selected, shelves, changes, onChange }: Readonly<ShelfChoicesProps>) {
  return shelves.map((shelf) => {
    const count = selected.filter((item) => item.categoryIds.includes(shelf.id)).length
    const mixed = !changes.has(shelf.id) && count > 0 && count < selected.length

    return (
      <label key={shelf.id} className='flex gap-2'>
        <input
          type='checkbox'
          checked={changes.get(shelf.id) ?? count === selected.length}
          ref={(element) => {
            if (element !== null) element.indeterminate = mixed
          }}
          onChange={(event) => {
            onChange(new Map(changes).set(shelf.id, event.target.checked))
          }}
        />
        {shelf.name}
        {mixed && ' · Certains de ces romans'}
      </label>
    )
  })
}
