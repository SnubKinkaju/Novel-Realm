import { BookOpen01Icon } from '@hugeicons/core-free-icons'
import { useState, type SubmitEvent } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { useImportNovel } from '../hooks/ingestion.mutations'
import { launchOutcome } from '../lib/launch-outcome.helpers'
import { LaunchMessage } from './launch-message'

const SLUG_FIELD_ID = 'admin-slug'

/** Imports one novel by its slug on the source; the field empties once the API has queued it. */
export function ImportNovelForm() {
  const [slug, setSlug] = useState('')
  const importNovel = useImportNovel()
  const trimmedSlug = slug.trim()
  const blocked = trimmedSlug === '' || importNovel.isPending

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()

    if (blocked) return
    importNovel.mutate(trimmedSlug, {
      onSuccess: () => {
        setSlug('')
      },
    })
  }

  return (
    <form onSubmit={submit} className='space-y-2'>
      <label htmlFor={SLUG_FIELD_ID} className='text-sm font-medium'>
        Importer un titre
      </label>
      <div className='flex flex-col gap-2 sm:flex-row'>
        <input
          id={SLUG_FIELD_ID}
          value={slug}
          onChange={(event) => {
            setSlug(event.target.value)
          }}
          placeholder='slug du roman (ex. shadow-slave)'
          autoCapitalize='none'
          autoCorrect='off'
          spellCheck={false}
          className='h-10 w-full rounded-md border border-border bg-input/30 px-3 text-sm outline-none transition-colors focus:border-ring/60'
        />
        <Button type='submit' disabled={blocked} className='shrink-0' data-icon='inline-start'>
          <Icon icon={BookOpen01Icon} size={16} />
          {importNovel.isPending ? 'Import…' : 'Importer'}
        </Button>
      </div>
      <p className='text-xs text-muted-foreground'>
        Le slug est la fin de l'URL du roman sur la source. L'import se fait en arrière-plan (peut durer plusieurs minutes pour un gros
        titre).
      </p>
      <LaunchMessage outcome={launchOutcome(importNovel.data, importNovel.error)} />
    </form>
  )
}
