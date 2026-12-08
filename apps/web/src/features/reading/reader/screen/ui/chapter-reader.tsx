import { useRef, useState } from 'react'
import { useQueryState } from 'nuqs'
import { paths } from '@/lib/routing/paths.constants'
import { READER_WIDTHS, useReaderPreferences } from '@/modules/preferences'
import { useNovelProgress, useReaderEvents } from '@/modules/reading-progress'
import { useArrowKeyNavigation } from '../../chrome/hooks/use-arrow-key-navigation'
import { useScrollChrome } from '../../chrome/hooks/use-scroll-chrome'
import { FloatingActions } from '../../chrome/ui/floating-actions'
import { ProgressRail } from '../../chrome/ui/progress-rail'
import { ReaderHeader } from '../../chrome/ui/reader-header'
import { usePositionSaving } from '../../position/hooks/use-position-saving'
import { useResumePosition } from '../../position/hooks/use-resume-position'
import { ReaderSettingsPanel } from '../../settings/panel/ui/reader-settings-panel'
import { ChapterArticle } from '../../text/ui/chapter-article'
import { ReaderMessage } from '../../text/ui/reader-message'
import { useReaderChapter } from '../hooks/use-reader-chapter'
import { readerPageStyle } from '../lib/reader-colors.helpers'

interface ChapterReaderProps {
  novelId: number
  chapterId: number
}

const pathOf = (novelId: number, chapterId: number | null) => (chapterId === null ? null : paths.chapter(novelId, chapterId))

function useReadingPosition(
  { novelId, chapterId }: ChapterReaderProps,
  shown: boolean,
  progress: { loaded: boolean; saved: number },
  save: (id: number, percent: number) => void,
) {
  const text = useRef<HTMLDivElement>(null)
  const [start] = useQueryState('start')
  const event = useReaderEvents(novelId)

  useResumePosition(chapterId, start === 'top' ? 0 : progress.saved, shown && progress.loaded, text)
  const finish = usePositionSaving({ chapterId, ready: shown, text, save, event })

  return { text, finish }
}

/**
 * The reader of a chapter, on a page of its own: the text in the reader's theme, a header that hides while reading
 * down, the progress, the arrows to the neighbouring chapters, and the settings panel. It saves where the reader stops
 * and brings them back there.
 */
export function ChapterReader({ novelId, chapterId }: Readonly<ChapterReaderProps>) {
  const { chapter, failure, novelTitle, previousId, nextId } = useReaderChapter(novelId, chapterId)
  const { progressById, readIds, loaded: progressLoaded, setRead, savePosition } = useNovelProgress(novelId)
  const { preferences, foreground, background } = useReaderPreferences()
  const [settingsOpen, setSettingsOpen] = useState(false)

  const chrome = useScrollChrome(chapter?.content ?? failure ?? '')
  const read = readIds.has(chapterId)
  const openSettings = () => {
    setSettingsOpen(true)
  }

  const { text, finish } = useReadingPosition(
    { novelId, chapterId },
    chapter?.id === chapterId,
    { loaded: progressLoaded, saved: read ? 0 : (progressById.get(chapterId)?.scrollPosition ?? 0) },
    savePosition,
  )

  useArrowKeyNavigation({ previous: pathOf(novelId, previousId), next: pathOf(novelId, nextId), enabled: !settingsOpen })

  return (
    <div className='dark relative min-h-screen' style={readerPageStyle(foreground, background)}>
      <ProgressRail progress={chrome.progress} />

      {!preferences.focusMode && (
        <ReaderHeader
          novelId={novelId}
          novelTitle={novelTitle}
          chapter={chapter === undefined ? null : { number: chapter.chapterNumber, read }}
          hidden={chrome.headerHidden}
          onToggleRead={() => {
            setRead(chapterId, !read)
          }}
          onOpenSettings={openSettings}
        />
      )}

      <div className='mx-auto px-5 py-10 sm:px-8 sm:py-14' style={{ maxWidth: READER_WIDTHS[preferences.widthId].max }}>
        {failure !== null && <ReaderMessage>{failure}</ReaderMessage>}
        {failure === null && chapter === undefined && <ReaderMessage>Chargement…</ReaderMessage>}
        {failure === null && chapter !== undefined && (
          <ChapterArticle
            novelId={novelId}
            chapter={chapter}
            textRef={text}
            onFinish={finish}
            preferences={preferences}
            foreground={foreground}
            previousId={previousId}
            nextId={nextId}
          />
        )}
      </div>

      <FloatingActions showBackToTop={chrome.showBackToTop} onOpenSettings={openSettings} />

      <ReaderSettingsPanel
        open={settingsOpen}
        onClose={() => {
          setSettingsOpen(false)
        }}
      />
    </div>
  )
}
