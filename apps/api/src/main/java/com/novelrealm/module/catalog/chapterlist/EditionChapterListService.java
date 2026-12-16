package com.novelrealm.module.catalog.chapterlist;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.catalog.chapterlist.EditionChaptersRequest.EditionAfterRequest;
import com.novelrealm.module.catalog.chapterlist.EditionChaptersResponse.EditionChapterResponse;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionChapterService.ListedChapter;

/**
 * The chapter lists the app reads: one read serves the first list of a novel, a refresh and the library update, which
 * all name the last chapter the app holds of each edition. Nothing is cached: one query reads every edition of the
 * request, each from its index of an edition and an id, and stops at {@value #CHAPTERS_PER_ANSWER} chapters in all, so
 * that no request of 200 editions builds a million rows.
 */
@Service
class EditionChapterListService {

    /** The chapters one answer holds, of every edition it names; a read goes on after the last chapter it gave. */
    static final int CHAPTERS_PER_ANSWER = 5_000;

    private static final long FROM_THE_START = 0L;

    private final EditionChapterService editionChapters;
    private final UserDirectoryService directory;
    private final AttemptThrottleService throttle;

    EditionChapterListService(EditionChapterService editionChapters, UserDirectoryService directory,
            AttemptThrottleService throttle) {
        this.editionChapters = editionChapters;
        this.directory = directory;
        this.throttle = throttle;
    }

    /**
     * The chapters of each edition named, once per edition and in the order of the request; an edition that does not
     * exist, or holds nothing past the chapter named, answers no chapter. Once the answer is full, the edition it
     * stopped in and those after it say that more follow, even those it did not reach.
     */
    @Transactional(readOnly = true)
    List<EditionChaptersResponse> chaptersAfter(String email, EditionChaptersRequest request) {
        throttle.requireChapterListAllowed(directory.requireIdByEmail(email));

        Map<Long, Long> afterIds = new LinkedHashMap<>();
        request.editions().forEach(edition -> afterIds.putIfAbsent(edition.editionId(), afterIdOf(edition)));

        List<ListedChapter> listed = editionChapters.chaptersAfterIds(afterIds, CHAPTERS_PER_ANSWER + 1,
                CHAPTERS_PER_ANSWER + 1);
        Long cutIn = listed.size() > CHAPTERS_PER_ANSWER ? listed.get(CHAPTERS_PER_ANSWER).editionId() : null;
        Map<Long, List<ListedChapter>> chapters = listed.stream().limit(CHAPTERS_PER_ANSWER)
                .collect(Collectors.groupingBy(ListedChapter::editionId));
        List<EditionChaptersResponse> answer = new ArrayList<>();
        boolean cut = false;

        for (Long editionId : afterIds.keySet()) {
            cut = cut || editionId.equals(cutIn);
            answer.add(responseOf(editionId, chapters.getOrDefault(editionId, List.of()), cut));
        }

        return answer;
    }

    private static long afterIdOf(EditionAfterRequest edition) {
        return Objects.requireNonNullElse(edition.afterChapterId(), FROM_THE_START);
    }

    private static EditionChaptersResponse responseOf(long editionId, List<ListedChapter> listed, boolean more) {
        List<EditionChapterResponse> chapters = listed.stream()
                .sorted(Comparator.comparingInt(ListedChapter::ordinal))
                .map(chapter -> new EditionChapterResponse(chapter.id(), chapter.address(), chapter.title(),
                        chapter.number(), chapter.ordinal(), chapter.publishedAt(), chapter.reportedAt()))
                .toList();

        return new EditionChaptersResponse(editionId, chapters, more);
    }
}
