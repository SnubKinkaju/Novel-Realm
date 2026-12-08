import type { NovelResumeResponse } from '@/lib/api/schema'
import { paths } from '@/lib/routing/paths.constants'

const PERCENT = 100
const LABELS = { START: 'Commencer', RESUME: 'Reprendre', REREAD: 'Relire depuis le début', EMPTY: '' } as const

/** Render the server's target independently of the visible table of contents. */
export function resumePointOf(novelId: number, resume: NovelResumeResponse | undefined) {
  const target = resume?.target
  const finished = resume?.lastFinished
  const start = resume?.mode === 'REREAD' ? '?start=top' : ''
  const position = target != null && target.scrollPosition > 0 ? ` · ${String(target.scrollPosition)} %` : ''
  const resumeLabel =
    resume?.mode === 'RESUME' && target != null
      ? `Reprendre ch. ${String(target.chapterNumber)}${position}`
      : LABELS[resume?.mode ?? 'EMPTY']

  return {
    resumeTo: target == null ? null : paths.chapter(novelId, target.chapterId) + start,
    finishedTo: finished == null ? null : paths.chapter(novelId, finished.chapterId) + '?start=top',
    resumeLabel,
    readCount: resume?.readChapters ?? 0,
  }
}

/** The share of the chapters read, as a whole percentage; 0 for a novel without chapters. */
export function readPercent(readCount: number, total: number): number {
  return total > 0 ? Math.round((readCount / total) * PERCENT) : 0
}
