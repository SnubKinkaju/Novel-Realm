import { Modal } from '@/components/modal/ui/modal'
import { Button } from '@/components/primitives/button'
import type { LibraryItemResponse, ShelfRowResponse } from '@/lib/api/schema'
import { useLibrarySelection } from '../hooks/use-library-selection'
import { NovelChoices, ShelfChoices } from './selection-choices'

interface BatchProps {
  items: readonly LibraryItemResponse[]
  shelves: readonly ShelfRowResponse[]
  onClose: () => void
}

export function LibrarySelection({ items, shelves, onClose }: Readonly<BatchProps>) {
  const selection = useLibrarySelection(items, onClose)
  const { step, selected, command, preview } = selection
  const error = command.error ?? preview.error
  const waiting = command.isPending || preview.isPending

  return (
    <Modal
      open
      onClose={() => {
        if (!waiting) onClose()
      }}
      title={'Sélection · ' + String(selected.length) + ' romans'}
    >
      <div className='grid gap-3'>
        {error ? (
          <>
            <p role='alert'>{error.message}</p>
            <Button disabled={waiting} onClick={selection.reload}>
              Actualiser la sélection
            </Button>
          </>
        ) : (
          <fieldset disabled={waiting} className='grid gap-3'>
            {step === 'choose' && !preview.data && (
              <>
                <NovelChoices items={selection.snapshot} picked={selection.picked} onChange={selection.setPicked} />
                <Button
                  disabled={selected.length === 0}
                  onClick={() => {
                    selection.setStep('file')
                  }}
                >
                  Ranger
                </Button>
                <Button
                  disabled={selected.length === 0}
                  onClick={() => {
                    preview.mutate()
                  }}
                >
                  Marquer les chapitres lus
                </Button>
                <Button
                  disabled={selected.length === 0}
                  variant='outline'
                  onClick={() => {
                    selection.setStep('remove')
                  }}
                >
                  Retirer de la bibliothèque
                </Button>
              </>
            )}
            {step === 'file' && (
              <>
                <ShelfChoices selected={selected} shelves={shelves} changes={selection.changes} onChange={selection.setChanges} />
                <Button
                  onClick={() => {
                    command.mutate({ kind: 'file', changes: selection.changes })
                  }}
                >
                  Appliquer
                </Button>
              </>
            )}
            {step === 'remove' && (
              <Button
                variant='destructive'
                onClick={() => {
                  command.mutate({ kind: 'remove' })
                }}
              >
                Retirer {selected.length} romans
              </Button>
            )}
            {preview.data && (
              <Button
                onClick={() => {
                  command.mutate({ kind: 'mark', version: preview.data.version })
                }}
              >
                Marquer {preview.data.unreadChapters} chapitres lus
              </Button>
            )}
          </fieldset>
        )}
        <Button disabled={waiting} variant='outline' onClick={onClose}>
          Annuler
        </Button>
      </div>
    </Modal>
  )
}
