package com.novelrealm.module.reading.progress;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.library.entry.LibraryEntryService;
import com.novelrealm.module.reading.resume.NovelResumeResponse;
import com.novelrealm.module.reading.resume.NovelResumeResponse.FinishedChapter;
import com.novelrealm.module.reading.resume.NovelResumeResponse.ResumeChapter;
import com.novelrealm.module.reading.resume.NovelResumeResponse.ResumeMode;

@Service
public class NovelResumeService {

    private static final int END = SaveChapterPositionRequest.END_OF_CHAPTER;

    private final NovelCatalogService novels;
    private final ChapterCatalogService catalog;
    private final ChapterProgressRepository repository;
    private final LibraryEntryService libraryEntries;
    private final EditionService editions;

    NovelResumeService(NovelCatalogService novels, ChapterCatalogService catalog, ChapterProgressRepository repository,
            LibraryEntryService libraryEntries, EditionService editions) {
        this.novels = novels;
        this.catalog = catalog;
        this.repository = repository;
        this.libraryEntries = libraryEntries;
        this.editions = editions;
    }

    /**
     * Resolve catalog order and reader progress together, in the edition the reader follows the novel through, else
     * in its default edition; the progress of a chapter the list lacks is left out. An id a merge absorbed resumes the
     * work it went to.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public NovelResumeResponse resolve(long userId, long requestedId) {
        long novelId = novels.requireCurrentNovel(requestedId).id();
        Long editionId = libraryEntries.editionOf(userId, novelId).orElseGet(() -> editions.defaultEditionOf(novelId));
        List<ChapterResponse> chapters = catalog.chaptersOfEdition(editionId);

        if (chapters.isEmpty()) {
            return new NovelResumeResponse(0, 0, ResumeMode.EMPTY, null, null);
        }

        Map<Long, ChapterResponse> byId = chapters.stream().collect(Collectors.toMap(ChapterResponse::id, Function.identity()));
        // The list may come from memory (ChapterIndexService): a chapter stored since has no place in it yet, and its
        // progress waits for the next reading of the list.
        List<ChapterProgressEntity> rows = repository.findInNovel(userId, novelId).stream()
                .filter(row -> byId.containsKey(row.getChapterId())).toList();
        Map<Long, ChapterProgressEntity> progress = rows.stream()
                .collect(Collectors.toMap(ChapterProgressEntity::getChapterId, Function.identity()));
        List<ChapterResponse> unread = chapters.stream()
                .filter(c -> !progress.containsKey(c.id()) || !progress.get(c.id()).isRead()).toList();
        var finished = rows.stream().filter(p -> p.getLastFinishedAt() != null)
                .max(Comparator.comparing(ChapterProgressEntity::getLastFinishedAt).thenComparing(ChapterProgressEntity::getChapterId))
                .map(p -> new FinishedChapter(p.getChapterId(), Objects.requireNonNull(byId.get(p.getChapterId())).chapterNumber(),
                        Objects.requireNonNull(p.getLastFinishedAt())));

        if (unread.isEmpty()) {
            return new NovelResumeResponse(chapters.size(), chapters.size(), ResumeMode.REREAD,
                    target(chapters.getFirst(), 0), finished.orElse(null));
        }

        var started = lastStarted(rows);
        ChapterResponse chapter = started.map(p -> byId.get(p.getChapterId())).orElse(unread.getFirst());
        ChapterProgressEntity row = progress.get(chapter.id());
        int read = chapters.size() - unread.size();
        ResumeMode mode = started.isEmpty() && read == 0 ? ResumeMode.START : ResumeMode.RESUME;

        return new NovelResumeResponse(chapters.size(), read, mode,
                target(chapter, row == null || row.getScrollPosition() == END ? 0 : row.getScrollPosition()), finished.orElse(null));
    }

    private static Optional<ChapterProgressEntity> lastStarted(List<ChapterProgressEntity> rows) {
        var candidates = rows.stream().filter(p -> !p.isRead() && p.getScrollPosition() < END).toList();
        var opened = candidates.stream().filter(p -> p.getLastOpenedAt() != null)
                .max(Comparator.comparing(ChapterProgressEntity::getLastOpenedAt)
                        .thenComparing(ChapterProgressEntity::getChapterId));

        if (opened.isPresent()) {
            return opened;
        }

        var legacy = candidates.stream().filter(p -> p.getScrollPosition() > 0).limit(2).toList();

        return legacy.size() == 1 ? Optional.of(legacy.getFirst()) : Optional.empty();
    }

    private static ResumeChapter target(ChapterResponse chapter, int position) {
        return new ResumeChapter(chapter.id(), chapter.chapterNumber(), position);
    }
}
