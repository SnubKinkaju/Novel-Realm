package com.novelrealm.module.catalog.chapter;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The chapters as the other modules see them, without their text: permanent ids the community names, each read by one
 * query, without a cache.
 */
@Service
public class ChapterLookupService {

    private final ChapterRepository chapterRepository;

    ChapterLookupService(ChapterRepository chapterRepository) {
        this.chapterRepository = chapterRepository;
    }

    /**
     * The chapter of this id.
     *
     * @throws ChapterNotFoundException when the chapter does not exist
     */
    @Transactional(readOnly = true)
    public ChapterResponse requireChapter(Long chapterId) {
        return chapterRepository.findSummaryById(chapterId).orElseThrow(() -> new ChapterNotFoundException(chapterId));
    }

    /** Whether the chapter exists, without loading it. */
    @Transactional(readOnly = true)
    public boolean exists(Long chapterId) {
        return chapterRepository.existsById(chapterId);
    }

    /** The chapters that exist among these ids, by id: an unknown id has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, ChapterResponse> chaptersByIds(Collection<Long> chapterIds) {
        if (chapterIds.isEmpty()) {
            return Map.of();
        }

        return chapterRepository.findSummariesByIdIn(chapterIds).stream()
                .collect(Collectors.toUnmodifiableMap(ChapterResponse::id, Function.identity()));
    }

    /** The chapters of every edition of a work in reading order. */
    @Transactional(readOnly = true)
    public List<ChapterResponse> chaptersOfNovel(Long novelId) {
        return chapterRepository.summaries(novelId);
    }

    /** The chapters of the absorbed work follow its editions to the kept work, in the transaction of the merge. */
    @Transactional
    public void moveToWork(Long absorbedNovelId, Long keptNovelId) {
        chapterRepository.moveToWork(absorbedNovelId, keptNovelId);
    }
}
