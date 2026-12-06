import type { ShelfRowResponse } from '@/lib/api/schema'
import { MenuSectionLabel } from './menu-section-label'
import { NewCategoryField } from './new-category-field'

interface ChecklistProps {
  shelves: readonly ShelfRowResponse[]
  ids: readonly number[]
  names: readonly string[]
  onIds: (ids: number[]) => void
  onNames: (names: string[]) => void
}

export function CategoryChecklist({ shelves, ids, names, onIds, onNames }: Readonly<ChecklistProps>) {
  return (
    <div>
      <MenuSectionLabel>Étagères</MenuSectionLabel>
      <div className='max-h-60 overflow-y-auto'>
        {shelves.map((shelf) => (
          <label key={shelf.id} className='flex items-center gap-2 rounded-md p-2 hover:bg-secondary'>
            <input
              type='checkbox'
              checked={ids.includes(shelf.id)}
              onChange={(event) => {
                onIds(event.target.checked ? [...ids, shelf.id] : ids.filter((id) => id !== shelf.id))
              }}
            />
            {shelf.name}
          </label>
        ))}
        {names.map((name) => (
          <label key={name} className='flex gap-2 p-2'>
            <input
              type='checkbox'
              checked
              onChange={() => {
                onNames(names.filter((value) => value !== name))
              }}
            />
            {name}
          </label>
        ))}
      </div>
      <NewCategoryField
        onCreate={(name, done) => {
          const existing = shelves.find((shelf) => shelf.name === name)

          if (existing === undefined) onNames([...new Set([...names, name])])
          else onIds([...new Set([...ids, existing.id])])
          done()
        }}
      />
    </div>
  )
}
