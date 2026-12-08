import type { Chapter } from '@/lib/novels/novel.types'
import type { ChapterProgress, MarkRequest } from '../types/chapter-list.types'

/** Marking more chapters than this at once asks first, as in the app. */
const CONFIRM_THRESHOLD = 15

type ProgressById = ReadonlyMap<number, ChapterProgress>

interface MarkWords {
  one: string
  many: string
}

const READ_WORDS: MarkWords = { one: 'lu', many: 'lus' }
const UNREAD_WORDS: MarkWords = { one: 'non lu', many: 'non lus' }

function wordsOf(request: Pick<MarkRequest, 'read'>): MarkWords {
  return request.read ? READ_WORDS : UNREAD_WORDS
}

function isRead(progressById: ProgressById, chapterId: number): boolean {
  return progressById.get(chapterId)?.read === true
}

/** The question before marking many chapters; marking unread keeps the position saved in each. */
function bulkQuestion(count: number, request: Pick<MarkRequest, 'read'>): string | null {
  if (count <= CONFIRM_THRESHOLD) return null

  const question = `Marquer ces ${String(count)} chapitres comme ${wordsOf(request).many} ?`

  return request.read ? question : `${question} La position enregistrée dans chacun est conservée.`
}

function hiddenNote(hidden: number): string {
  return hidden === 1 ? "L'un d'eux est masqué par les filtres." : `${String(hidden)} d'entre eux sont masqués par les filtres.`
}

/** Marking read "up to here" includes the chapter it starts from: the label says so, with the words of the app. */
export function upToLabel(chapterNumber: number): string {
  return `Marquer lus jusqu'au chapitre ${String(chapterNumber)} inclus`
}

/** What a mark did, counted on the chapters whose state changed. */
export function readNotice(request: MarkRequest): string {
  const words = wordsOf(request)
  const count = request.ids.length

  if (count === 0) return `Ces chapitres étaient déjà ${words.many}`

  return count === 1 ? `1 chapitre marqué ${words.one}` : `${String(count)} chapitres marqués ${words.many}`
}

/** A refused mark names the chapter when it is alone. */
export function readFailure(request: MarkRequest): string {
  const words = wordsOf(request)
  const [single] = request.numbers

  return request.numbers.length === 1 && single !== undefined
    ? `Le chapitre ${String(single)} n'a pas pu être marqué ${words.one}. Réessayez.`
    : `${String(request.numbers.length)} chapitres n'ont pas pu être marqués ${words.many}. Réessayez.`
}

/** "Up to here" follows the whole order of the novel: the question says how many chapters the filters hide. */
export function upToQuestion(count: number, chapterNumber: number, hidden: number): string | null {
  if (hidden === 0 && count <= CONFIRM_THRESHOLD) return null

  const question = `Marquer comme lus les ${String(count)} chapitres jusqu'au chapitre ${String(chapterNumber)} inclus ?`

  return hidden === 0 ? question : `${question} ${hiddenNote(hidden)}`
}

/** Marks read every chapter up to the target included, by number, whatever the filters show; only those not read. */
export function upToRequest(
  chapters: readonly Chapter[],
  target: Chapter,
  shownIds: ReadonlySet<number>,
  progressById: ProgressById,
): MarkRequest {
  const changing = chapters
    .filter((chapter) => chapter.chapterNumber <= target.chapterNumber && !isRead(progressById, chapter.id))
    .sort((left, right) => left.chapterNumber - right.chapterNumber)
  const hidden = changing.filter((chapter) => !shownIds.has(chapter.id)).length

  return {
    ids: changing.map((chapter) => chapter.id),
    numbers: changing.map((chapter) => chapter.chapterNumber),
    read: true,
    question: upToQuestion(changing.length, target.chapterNumber, hidden),
  }
}

/** Marks the selected chapters among those shown whose state changes, in the order shown. */
export function selectionRequest(
  shown: readonly Chapter[],
  selected: ReadonlySet<number>,
  mark: Pick<MarkRequest, 'read'>,
  progressById: ProgressById,
): MarkRequest {
  const changing = shown.filter((chapter) => selected.has(chapter.id) && isRead(progressById, chapter.id) !== mark.read)

  return {
    ids: changing.map((chapter) => chapter.id),
    numbers: changing.map((chapter) => chapter.chapterNumber),
    read: mark.read,
    question: bulkQuestion(changing.length, mark),
  }
}
