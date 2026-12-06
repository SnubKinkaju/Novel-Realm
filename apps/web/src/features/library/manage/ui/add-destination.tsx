import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { call } from '@/lib/api/api.call'
import { under } from '@/lib/api/api.query'
import type { ShelfPreferenceResponse, ShelfRowResponse } from '@/lib/api/schema'
import { shelfPreferenceQuery } from '@/modules/shelving'

export function AddDestination({ shelves }: Readonly<{ shelves: readonly ShelfRowResponse[] }>) {
  const client = useQueryClient()
  const preference = useQuery(shelfPreferenceQuery)
  const save = useMutation({
    mutationFn: (body: ShelfPreferenceResponse) => call('put', '/api/library/preferences', { body }),
    onSettled: () => client.invalidateQueries(under('/api/library/preferences')),
  })
  const current = preference.data

  return (
    <label className='grid gap-1 text-sm'>
      Lors de l’ajout d’un roman
      <select
        className='rounded-md border bg-background p-2'
        disabled={save.isPending || current === undefined}
        value={current?.categoryId ?? current?.mode ?? 'UNCATEGORIZED'}
        onChange={(event) => {
          const value = event.target.value

          save.mutate(
            value === 'ASK' || value === 'UNCATEGORIZED'
              ? { mode: value, categoryId: null }
              : { mode: 'CATEGORY', categoryId: Number(value) },
          )
        }}
      >
        <option value='UNCATEGORIZED'>Sans étagère</option>
        <option value='ASK'>Toujours demander</option>
        {shelves.map((shelf) => (
          <option key={shelf.id} value={shelf.id}>
            {shelf.name}
          </option>
        ))}
      </select>
      {save.error && <span role='alert'>{save.error.message}</span>}
    </label>
  )
}
