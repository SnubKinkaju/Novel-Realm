import { useMemo, type CSSProperties, type RefObject } from 'react'
import type { ChapterDetailResponse } from '@/lib/api/schema'
import { useChapterNotificationRead } from '@/modules/notifications'
import { READER_FONTS, type ReaderPreferences } from '@/modules/preferences'
import { fadedForeground } from '../../screen/lib/reader-colors.helpers'
import { splitParagraphs } from '../lib/chapter-text.helpers'
import { ChapterNav } from './chapter-nav'

interface ChapterArticleProps {
  /** The novel of the address, which the links to the neighbouring chapters keep. */
  novelId: number
  chapter: ChapterDetailResponse
  preferences: ReaderPreferences
  foreground: string
  textRef: RefObject<HTMLDivElement | null>
  onFinish: () => void
  previousId: number | null
  nextId: number | null
}

function proseStyle(preferences: ReaderPreferences, foreground: string): CSSProperties {
  return {
    color: foreground,
    fontFamily: READER_FONTS[preferences.fontId].stack,
    fontSize: `${String(preferences.fontSize)}px`,
    lineHeight: preferences.lineHeight,
    fontWeight: preferences.fontWeight,
    textAlign: preferences.justify ? 'justify' : 'left',
  }
}

/** The chapter's title and text, laid out with the reader's settings, then the way to its neighbours. */
export function ChapterArticle({
  novelId,
  chapter,
  preferences,
  foreground,
  previousId,
  nextId,
  textRef,
  onFinish,
}: Readonly<ChapterArticleProps>) {
  useChapterNotificationRead(chapter.id)

  const paragraphs = useMemo(() => splitParagraphs(chapter.content), [chapter.content])
  const paragraphStyle = { marginBottom: `${String(preferences.paragraphGap)}em` }
  const untitled = chapter.title.trim() === ''

  return (
    <article>
      {!untitled && (
        <p className='mb-1 text-xs font-semibold uppercase tracking-wide' style={{ color: 'var(--reader-fg)', opacity: 0.6 }}>
          Chapitre {chapter.chapterNumber}
        </p>
      )}
      <h1
        className='text-3xl font-bold tracking-tight'
        style={{ color: 'var(--reader-fg)', fontFamily: READER_FONTS[preferences.fontId].stack }}
      >
        {untitled ? `Chapitre ${String(chapter.chapterNumber)}` : chapter.title}
      </h1>

      <div className='mt-6 mb-9 h-px' style={{ background: fadedForeground(14) }} />

      <div ref={textRef} style={proseStyle(preferences, foreground)}>
        {paragraphs.map((paragraph) => (
          <p key={paragraph.id} style={paragraphStyle}>
            {paragraph.text}
          </p>
        ))}
      </div>

      <ChapterNav onFinish={onFinish} novelId={novelId} previousId={previousId} nextId={nextId} />
    </article>
  )
}
