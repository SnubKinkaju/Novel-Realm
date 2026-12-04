package com.novelrealm.module.discussion.thread;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository.ChapterCommentCount;

/** How many live messages the chapters carry, replies included, without loading any of them. */
@Service
class ChapterCommentCountService {

    private final ChapterCommentRepository commentRepository;
    private final ChapterCatalogService chapterCatalog;
    private final NovelCatalogService novelCatalog;

    ChapterCommentCountService(
            ChapterCommentRepository commentRepository,
            ChapterCatalogService chapterCatalog,
            NovelCatalogService novelCatalog) {
        this.commentRepository = commentRepository;
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
    }

    @Transactional(readOnly = true)
    long count(Long chapterId) {
        chapterCatalog.requireChapter(chapterId);

        return commentRepository.countByChapterIdAndDeletedAtIsNull(chapterId);
    }

    /** The count of each chapter of a novel, for its list of chapters; a chapter without message is absent. */
    @Transactional(readOnly = true)
    Map<Long, Long> countsByNovel(Long novelId) {
        novelCatalog.requireNovel(novelId);
        List<Long> chapterIds = chapterCatalog.chaptersOfNovel(novelId).stream().map(ChapterResponse::id).toList();

        if (chapterIds.isEmpty()) {
            return Map.of();
        }

        return commentRepository.countByChapters(chapterIds).stream()
                .collect(Collectors.toMap(ChapterCommentCount::getChapterId, ChapterCommentCount::getCount));
    }
}
