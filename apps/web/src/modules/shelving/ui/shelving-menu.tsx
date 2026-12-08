import { FavouriteIcon } from '@hugeicons/core-free-icons'
import { useMutation } from '@tanstack/react-query'
import { Icon } from '@/components/icon/ui/icon'
import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'
import { useNovelShelving } from '../hooks/use-novel-shelving'
import { changeReadingStatus, removeFromLibrary } from '../lib/shelving.service'
import { CategoryChecklist } from './category-checklist'
import { ReadingStatusPicker } from './reading-status-picker'

export function ShelvingMenu({ novelId, labelled = false }: Readonly<{ novelId: number; labelled?: boolean }>) {
  const { entry, draft, setDraft, notice, setNotice, command, refresh, error: commandError } = useNovelShelving(novelId)
  const edit = useMutation({
    mutationFn: (status: NonNullable<typeof entry>['status'] | null) =>
      status === null ? removeFromLibrary(novelId) : changeReadingStatus(novelId, status),
    onSuccess: () => {
      setDraft(null)
      setNotice('')

      return refresh()
    },
  })
  const label = entry === undefined ? 'Ajouter à ma bibliothèque' : 'Ranger'
  const error = commandError ?? edit.error

  return (
    <div className='relative'>
      <button
        type='button'
        aria-label={label}
        title={label}
        disabled={command.isPending}
        className='inline-flex min-h-9 items-center gap-2 rounded-full bg-background/85 px-2.5 text-foreground ring-1 ring-border hover:bg-accent'
        onClick={() => {
          command.mutate(entry === undefined ? 'add' : 'open')
        }}
      >
        <Icon icon={FavouriteIcon} size={17} className={entry === undefined ? '' : 'fill-current text-primary'} />
        {labelled && label}
      </button>
      {notice !== '' && draft === null && (
        <button
          className='absolute right-0 z-30 w-max rounded-lg bg-popover p-2 text-sm shadow'
          onClick={() => {
            command.mutate('open')
          }}
        >
          {' '}
          {notice} · Ranger
        </button>
      )}
      {error && draft === null && <span role='alert'>{error.message}</span>}
      <Modal
        open={draft !== null}
        onClose={() => {
          setDraft(null)
        }}
        title='Ranger le roman'
      >
        {draft !== null && (
          <div className='grid gap-3'>
            <CategoryChecklist
              shelves={draft.summary.categories}
              ids={draft.ids}
              names={draft.names}
              onIds={(ids) => {
                setDraft({ ...draft, ids })
              }}
              onNames={(names) => {
                setDraft({ ...draft, names })
              }}
            />
            {entry && (
              <>
                <p>Mon statut de lecture</p>
                <ReadingStatusPicker
                  current={entry.status}
                  onChange={(status) => {
                    edit.mutate(status)
                  }}
                />
                <Button
                  variant='ghost'
                  onClick={() => {
                    edit.mutate(null)
                  }}
                >
                  Retirer de la bibliothèque
                </Button>
              </>
            )}
            {error && <p role='alert'>{error.message}</p>}
            {notice !== '' && <p role='status'>{notice}</p>}
            <div className='flex justify-end gap-2'>
              <Button
                variant='outline'
                onClick={() => {
                  setDraft(null)
                }}
              >
                Annuler
              </Button>
              <Button
                disabled={command.isPending || edit.isPending}
                onClick={() => {
                  command.mutate('apply')
                }}
              >
                Appliquer
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  )
}
