import { useState } from 'react'
import { readFailure, readNotice } from '../lib/chapter-marks.helpers'
import type { ChapterActions, MarkRequest } from '../types/chapter-list.types'

interface PendingMark {
  request: MarkRequest
  bookmark?: boolean
  onDone: () => void
}

type Batch = Parameters<ChapterActions['onMarkBatch']>[0]

type BookmarkChange = 'added' | 'removed'

const BOOKMARK_VERBS: Record<BookmarkChange, { one: string; many: string }> = {
  added: { one: 'ajouté', many: 'ajoutés' },
  removed: { one: 'retiré', many: 'retirés' },
}

function bookmarkNotice(count: number, change: BookmarkChange): string {
  if (count === 0) return 'Aucun signet modifié'

  const verb = BOOKMARK_VERBS[change]

  if (count === 1) return `1 signet ${verb.one}`

  return `${String(count)} signets ${verb.many}`
}

function useBatchSubmission(write: ChapterActions['onMarkBatch'], setNotice: (notice: string) => void) {
  const [busy, setBusy] = useState(false)

  function submit(batch: Batch, done: (ids: number[]) => void, failure: string) {
    if (batch.ids.length === 0) {
      done([])

      return
    }

    setBusy(true)
    write(batch, {
      onSuccess: (ids) => {
        setBusy(false)
        done(ids)
      },
      onError: () => {
        setBusy(false)
        setNotice(failure)
      },
    })
  }

  return { busy, submit }
}

function useBatchFeedback(write: ChapterActions['onMarkBatch']) {
  const [notice, setNotice] = useState('')
  const [inverse, setInverse] = useState<Batch | null>(null)
  const { busy, submit } = useBatchSubmission(write, setNotice)

  function apply({ request, onDone, bookmark = false }: PendingMark) {
    setInverse(null)
    const failure = bookmark ? 'Impossible de modifier les signets. Réessayez.' : readFailure(request)

    submit(
      { ids: request.ids, enabled: request.read, bookmark },
      (ids) => {
        const change: BookmarkChange = request.read ? 'added' : 'removed'

        setNotice(bookmark ? bookmarkNotice(ids.length, change) : readNotice({ ...request, ids }))

        if (ids.length > 0) setInverse({ ids, enabled: !request.read, bookmark })
        onDone()
      },
      failure,
    )
  }

  function undo() {
    if (inverse === null) return

    submit(
      inverse,
      () => {
        setNotice('Modification annulée')
        setInverse(null)
      },
      'Annulation impossible. Réessayez.',
    )
  }

  return {
    notice,
    busy,
    apply,
    undo: inverse === null ? null : undo,
    dismiss: () => {
      setNotice('')
      setInverse(null)
    },
  }
}

export function useChapterMarking(write: ChapterActions['onMarkBatch']) {
  const [pending, setPending] = useState<PendingMark | null>(null)
  const feedback = useBatchFeedback(write)

  return {
    ...feedback,
    question: pending?.request.question ?? null,
    bookmark: (ids: number[], enabled: boolean, onDone: () => void) => {
      feedback.apply({ request: { ids, read: enabled, numbers: [], question: null }, bookmark: true, onDone })
    },
    mark: (request: MarkRequest, onDone: () => void = () => undefined) => {
      if (request.question === null || request.ids.length === 0) feedback.apply({ request, onDone })
      else setPending({ request, onDone })
    },
    confirm: () => {
      if (pending !== null) feedback.apply(pending)
      setPending(null)
    },
    cancel: () => {
      setPending(null)
    },
  }
}
