package com.novelrealm.module.catalog.chapterlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.account.throttle.TooManyAttemptsException;
import com.novelrealm.module.catalog.chapterlist.EditionChaptersRequest.EditionAfterRequest;
import com.novelrealm.module.catalog.chapterlist.EditionChaptersResponse.EditionChapterResponse;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionChapterService.ListedChapter;

class EditionChapterListServiceTest {

    private static final Instant REPORTED = Instant.parse("2026-12-14T08:00:00Z");
    private static final String EMAIL = "reader@example.com";
    private static final long MEMBER_ID = 7L;

    private final EditionChapterService editionChapters = mock(EditionChapterService.class);
    private final UserDirectoryService directory = mock(UserDirectoryService.class);
    private final AttemptThrottleService throttle = mock(AttemptThrottleService.class);
    private final EditionChapterListService chapterLists =
            new EditionChapterListService(editionChapters, directory, throttle);

    @BeforeEach
    void signIn() {
        when(directory.requireIdByEmail(EMAIL)).thenReturn(MEMBER_ID);
    }

    @Test
    void readsEachEditionOnceInTheOrderAskedAndAnswersOneWithNothingNew() {
        when(editionChapters.chaptersAfterIds(anyMap(), anyInt(), anyInt()))
                .thenReturn(List.of(chapter(5L, 41L, 2), chapter(5L, 42L, 1)));

        List<EditionChaptersResponse> lists = chapterLists.chaptersAfter(EMAIL, request(
                after(6L, null), after(5L, 40L), after(6L, 12L)));

        Map<Long, Long> asked = new LinkedHashMap<>();
        asked.put(6L, 0L);
        asked.put(5L, 40L);
        verify(editionChapters).chaptersAfterIds(asked, EditionChapterListService.CHAPTERS_PER_ANSWER + 1,
                EditionChapterListService.CHAPTERS_PER_ANSWER + 1);
        assertThat(lists).extracting(EditionChaptersResponse::editionId).containsExactly(6L, 5L);
        assertThat(lists.getFirst().chapters()).isEmpty();
        assertThat(lists.get(1).chapters()).extracting(EditionChapterResponse::id).containsExactly(42L, 41L);
        assertThat(lists.get(1).more()).isFalse();
    }

    @Test
    void cutsAnEditionAtTheLimitOfTheAnswerAndSaysMoreFollow() {
        int limit = EditionChapterListService.CHAPTERS_PER_ANSWER;
        when(editionChapters.chaptersAfterIds(anyMap(), anyInt(), anyInt()))
                .thenReturn(LongStream.rangeClosed(1, limit + 1).mapToObj(id -> chapter(5L, id, (int) id)).toList());

        EditionChaptersResponse list = chapterLists.chaptersAfter(EMAIL, request(after(5L, null))).getFirst();

        assertThat(list.more()).isTrue();
        assertThat(list.chapters()).hasSize(limit);
        assertThat(list.chapters().getLast().id()).isEqualTo(limit);
    }

    @Test
    void oneAnswerHoldsAtMostItsLimitOfEveryEditionAndTheEditionsItStoppedAtSayMoreFollow() {
        int limit = EditionChapterListService.CHAPTERS_PER_ANSWER;
        List<ListedChapter> listed = new ArrayList<>(
                LongStream.rangeClosed(1, 3).mapToObj(id -> chapter(4L, id, (int) id)).toList());
        LongStream.rangeClosed(10, limit + 7L).mapToObj(id -> chapter(5L, id, (int) id)).forEach(listed::add);
        when(editionChapters.chaptersAfterIds(anyMap(), anyInt(), anyInt())).thenReturn(listed);

        List<EditionChaptersResponse> lists = chapterLists.chaptersAfter(EMAIL,
                request(after(4L, null), after(5L, 9L), after(6L, null)));

        assertThat(lists).extracting(EditionChaptersResponse::more).containsExactly(false, true, true);
        assertThat(lists.stream().mapToInt(list -> list.chapters().size()).sum()).isEqualTo(limit);
        assertThat(lists.get(1).chapters().getLast().id()).isEqualTo(limit + 6L);
        assertThat(lists.get(2).chapters()).isEmpty();
    }

    @Test
    void countsEachReadAgainstTheLimitOfTheMemberAndReadsNothingPastIt() {
        doThrow(new TooManyAttemptsException(Duration.ofMinutes(5))).when(throttle).requireChapterListAllowed(MEMBER_ID);

        assertThatThrownBy(() -> chapterLists.chaptersAfter(EMAIL, request(after(5L, null))))
                .isInstanceOf(TooManyAttemptsException.class);
        verify(editionChapters, never()).chaptersAfterIds(anyMap(), anyInt(), anyInt());
    }

    private static EditionChaptersRequest request(EditionAfterRequest... editions) {
        return new EditionChaptersRequest(List.of(editions));
    }

    private static EditionAfterRequest after(long editionId, @Nullable Long chapterId) {
        return new EditionAfterRequest(editionId, chapterId);
    }

    private static ListedChapter chapter(long editionId, long id, int ordinal) {
        return new ListedChapter(editionId, id, "/c/" + id, "Chapter " + id, null, ordinal, null, REPORTED);
    }
}
