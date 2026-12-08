package com.novelrealm.module.reading.history;

import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.reading.progress.ChapterProgressResponse;
import com.novelrealm.module.reading.progress.ChapterProgressService;

/**
 * The reading history: every chapter the reader opened, read or only started, which is every row of their progress, or
 * only the latest of each novel. The history has no table of its own; clearing it clears that progress.
 */
@Service
class HistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ChapterProgressService progressService;
    private final UserDirectoryService userDirectory;
    private final ChapterCatalogService chapterCatalog;
    private final NovelCatalogService novelCatalog;

    HistoryService(
            ChapterProgressService progressService,
            UserDirectoryService userDirectory,
            ChapterCatalogService chapterCatalog,
            NovelCatalogService novelCatalog) {
        this.progressService = progressService;
        this.userDirectory = userDirectory;
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
    }

    @Transactional(readOnly = true)
    Page<HistoryEntryResponse> getHistory(String email, HistoryPageRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        PageRequest page = PageRequest.of(Math.max(0, request.page()), Math.clamp(request.size(), 1, MAX_PAGE_SIZE));
        Long novelId = request.novelId();
        Page<ChapterProgressResponse> progress = switch (request.order()) {
            case DATE -> request.latestOnly()
                    ? progressService.latestHistoryByDate(userId, novelId, page)
                    : progressService.historyByDate(userId, novelId, page);
            case NOVEL -> request.latestOnly()
                    ? progressService.latestHistoryByNovel(userId, novelId, page)
                    : progressService.historyByNovel(userId, novelId, page);
        };

        return toResponses(progress);
    }

    @Transactional
    void clearAll(String email) {
        progressService.forgetAll(userDirectory.requireIdByEmail(email));
    }

    /** Clearing a novel the reader never opened changes nothing. */
    @Transactional
    void clearNovel(String email, Long novelId) {
        progressService.forgetNovel(userDirectory.requireIdByEmail(email), novelId);
    }

    private Page<HistoryEntryResponse> toResponses(Page<ChapterProgressResponse> progress) {
        Map<Long, ChapterResponse> chapters = chapterCatalog.chaptersByIds(
                progress.map(ChapterProgressResponse::chapterId).toList());
        Map<Long, NovelResponse> novels = novelCatalog.novelsByIds(
                chapters.values().stream().map(ChapterResponse::novelId).distinct().toList());

        return progress.map(entry -> {
            ChapterResponse chapter = Objects.requireNonNull(chapters.get(entry.chapterId()));

            return HistoryEntryResponse.from(entry, chapter, Objects.requireNonNull(novels.get(chapter.novelId())));
        });
    }
}
