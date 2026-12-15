package com.novelrealm.module.reading.progress;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

/**
 * The reading progress of a reader, chapter by chapter, which the history and the reading stats read too. A change is
 * flushed before its response is built, so that the response carries the time the update callback sets.
 */
@Service
public class ChapterProgressService {

    private final ChapterProgressRepository progressRepository;
    private final UserDirectoryService userDirectory;
    private final ChapterCatalogService chapterCatalog;
    private final WorkMergeLogService mergeLog;

    ChapterProgressService(
            ChapterProgressRepository progressRepository,
            UserDirectoryService userDirectory,
            ChapterCatalogService chapterCatalog,
            WorkMergeLogService mergeLog) {
        this.progressRepository = progressRepository;
        this.userDirectory = userDirectory;
        this.chapterCatalog = chapterCatalog;
        this.mergeLog = mergeLog;
    }

    @Transactional
    ChapterProgressResponse setRead(String email, Long chapterId, boolean read) {
        ChapterProgressEntity progress = findOrStart(writer(email), chapterId);
        progress.setRead(read);

        return ChapterProgressResponse.from(progressRepository.saveAndFlush(progress));
    }

    /** Reaching the end of the chapter marks it read; moving back never marks it unread. */
    @Transactional
    ChapterProgressResponse savePosition(String email, Long chapterId, int percent) {
        ChapterProgressEntity progress = findOrStart(writer(email), chapterId);
        progress.setScrollPosition(percent);

        if (percent >= SaveChapterPositionRequest.END_OF_CHAPTER) {
            progress.setRead(true);
        }

        return ChapterProgressResponse.from(progressRepository.saveAndFlush(progress));
    }

    /** Marks the chapters that exist among the requested ones, in the order of the request; unknown ids are skipped. */
    @Transactional
    List<ChapterProgressResponse> setReadBatch(String email, BatchMarkChaptersReadRequest request) {
        Long userId = writer(email);
        Set<Long> knownChapterIds = chapterCatalog.chaptersByIds(request.chapterIds()).keySet();
        Map<Long, ChapterProgressEntity> existing = progressRepository
                .findByUserIdAndChapterIdIn(userId, knownChapterIds).stream()
                .collect(Collectors.toMap(ChapterProgressEntity::getChapterId, Function.identity()));

        List<ChapterProgressEntity> marked = request.chapterIds().stream()
                .distinct()
                .filter(knownChapterIds::contains)
                .map(chapterId -> existing.getOrDefault(chapterId, new ChapterProgressEntity(userId, chapterId)))
                .toList();
        marked.forEach(progress -> progress.setRead(request.read()));
        return progressRepository.saveAllAndFlush(marked).stream()
                .map(ChapterProgressResponse::from)
                .toList();
    }

    /** The progress of the reader in a novel; an id a merge absorbed answers that of the work it went to. */
    @Transactional(readOnly = true)
    List<ChapterProgressResponse> getNovelProgress(String email, Long novelId) {
        Long userId = userDirectory.requireIdByEmail(email);

        return progressRepository.findInNovel(userId, mergeLog.currentWorkOf(novelId)).stream()
                .map(ChapterProgressResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    List<NovelProgressSummaryResponse> getSummary(String email) {
        return summarize(userDirectory.requireIdByEmail(email));
    }

    /**
     * Every novel with chapters, with how many of them the reader has read, zero when none, in the edition the reader
     * follows it through, else in its default edition.
     */
    @Transactional(readOnly = true)
    public List<NovelProgressSummaryResponse> summarize(Long userId) {
        return progressRepository.countChaptersPerNovel(userId).stream()
                .map(novel -> new NovelProgressSummaryResponse(
                        novel.getNovelId(), novel.getTotalChapters(), novel.getReadChapters()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long countReadChapters(Long userId) {
        return progressRepository.countByUserIdAndReadTrue(userId);
    }

    /** The calendar days the reader read on, each once and in no order: a chapter counts on its latest activity. */
    @Transactional(readOnly = true)
    public List<LocalDate> readingDays(Long userId) {
        return progressRepository.findActivityDates(userId);
    }

    /** Every chapter the reader opened, the latest reading first; a null novel keeps every novel. */
    @Transactional(readOnly = true)
    public Page<ChapterProgressResponse> historyByDate(Long userId, @Nullable Long novelId, Pageable page) {
        return progressRepository.findHistoryByDate(userId, novelId, page).map(ChapterProgressResponse::from);
    }

    /** Every chapter the reader opened, by novel title then chapter number; a null novel keeps every novel. */
    @Transactional(readOnly = true)
    public Page<ChapterProgressResponse> historyByNovel(Long userId, @Nullable Long novelId, Pageable page) {
        return progressRepository.findHistoryByNovel(userId, novelId, page).map(ChapterProgressResponse::from);
    }

    /** The latest reading of each novel the reader opened, the latest first; a null novel keeps every novel. */
    @Transactional(readOnly = true)
    public Page<ChapterProgressResponse> latestHistoryByDate(Long userId, @Nullable Long novelId, Pageable page) {
        return progressRepository.findLatestHistoryByDate(userId, novelId, page).map(ChapterProgressResponse::from);
    }

    /** The latest reading of each novel the reader opened, by novel title; a null novel keeps every novel. */
    @Transactional(readOnly = true)
    public Page<ChapterProgressResponse> latestHistoryByNovel(Long userId, @Nullable Long novelId, Pageable page) {
        return progressRepository.findLatestHistoryByNovel(userId, novelId, page).map(ChapterProgressResponse::from);
    }

    @Transactional
    public void forgetAll(Long userId) {
        userDirectory.lockWriter(userId);
        progressRepository.deleteByUserId(userId);
    }

    @Transactional
    public void forgetNovel(Long userId, Long novelId) {
        userDirectory.lockWriter(userId);
        progressRepository.deleteInNovel(userId, novelId);
    }

    @Transactional
    void open(String email, Long chapterId) {
        ChapterProgressEntity progress = findOrStart(writer(email), chapterId);
        progress.open();
        progressRepository.save(progress);
    }

    @Transactional
    void finish(String email, Long chapterId) {
        ChapterProgressEntity progress = findOrStart(writer(email), chapterId);
        progress.finish();
        progressRepository.save(progress);
    }

    private Long writer(String email) {
        Long userId = userDirectory.requireIdByEmail(email);
        userDirectory.lockWriter(userId);

        return userId;
    }

    private ChapterProgressEntity findOrStart(Long userId, Long chapterId) {
        return progressRepository.findByUserIdAndChapterId(userId, chapterId)
                .orElseGet(() -> {
                    chapterCatalog.requireChapter(chapterId);

                    return new ChapterProgressEntity(userId, chapterId);
                });
    }
}
