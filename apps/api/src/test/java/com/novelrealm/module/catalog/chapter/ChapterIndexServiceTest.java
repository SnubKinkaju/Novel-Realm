package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

class ChapterIndexServiceTest {

    private static final long NOVEL_ID = 19L;
    private static final long OTHER_EDITION_ID = 23L;
    /** Room for two lists of two chapters. */
    private static final int BUDGET = 4;
    private static final ChapterResponse FIRST = new ChapterResponse(1L, NOVEL_ID, NOVEL_ID, 1, "One", null,
            Instant.EPOCH);
    private static final ChapterResponse SECOND = new ChapterResponse(2L, NOVEL_ID, NOVEL_ID, 2, "Two", null,
            Instant.EPOCH);

    private final ChapterRepository chapters = mock(ChapterRepository.class);
    private final AtomicLong now = new AtomicLong();
    private final ChapterIndexService index = new ChapterIndexService(chapters, now::get, BUDGET);

    @Test
    void theListOfANovelIsReadOnceThenAnsweredFromMemory() {
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, SECOND));

        ChapterIndexService.ChapterIndex first = index.of(NOVEL_ID);
        ChapterIndexService.ChapterIndex again = index.of(NOVEL_ID);

        assertThat(again).isSameAs(first);
        assertThat(first.chapters()).containsExactly(FIRST, SECOND);
        verify(chapters, times(1)).summaries(NOVEL_ID);
    }

    @Test
    void aChapterStoredMakesTheListReadAgainUnderANewTag() {
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST), List.of(FIRST, SECOND));
        String before = index.of(NOVEL_ID).tag();

        index.forget(NOVEL_ID);
        ChapterIndexService.ChapterIndex after = index.of(NOVEL_ID);

        assertThat(after.chapters()).containsExactly(FIRST, SECOND);
        assertThat(after.tag()).isNotEqualTo(before).startsWith("W/\"").endsWith("\"");
    }

    @Test
    void anAddressReportedForAChapterGivesTheListANewTag() {
        ChapterResponse located = new ChapterResponse(2L, NOVEL_ID, NOVEL_ID, 2, "Two", "/novel/saga/2", Instant.EPOCH);
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, SECOND), List.of(FIRST, located));
        String before = index.of(NOVEL_ID).tag();

        index.forget(NOVEL_ID);

        assertThat(index.of(NOVEL_ID).tag()).isNotEqualTo(before);
    }

    @Test
    void aPublicationDateReportedForAChapterGivesTheListANewTag() {
        ChapterResponse dated = new ChapterResponse(2L, NOVEL_ID, NOVEL_ID, 2, "Two", null, Instant.EPOCH,
                Instant.parse("2024-03-01T08:00:00Z"));
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, SECOND), List.of(FIRST, dated));
        String before = index.of(NOVEL_ID).tag();

        index.forget(NOVEL_ID);

        assertThat(index.of(NOVEL_ID).tag()).isNotEqualTo(before);
    }

    @Test
    void theListOfAnEditionKeepsItsChaptersAndTheTagOfTheNovel() {
        ChapterResponse elsewhere = new ChapterResponse(3L, NOVEL_ID, OTHER_EDITION_ID, 1, "One", null, Instant.EPOCH);
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, elsewhere, SECOND));
        ChapterIndexService.ChapterIndex ofNovel = index.of(NOVEL_ID);

        ChapterIndexService.ChapterIndex ofEdition = ofNovel.ofEdition(NOVEL_ID);

        assertThat(ofEdition.chapters()).containsExactly(FIRST, SECOND);
        assertThat(ofEdition.tag()).isEqualTo(ofNovel.tag());
        assertThat(ofNovel.ofEdition(OTHER_EDITION_ID).chapters()).containsExactly(elsewhere);
    }

    @Test
    void theListOfAWorkOfOneEditionIsItsWholeListWithoutAskingForItsDefaultEdition() {
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, SECOND));
        ChapterIndexService.ChapterIndex ofNovel = index.of(NOVEL_ID);

        assertThat(ofNovel.ofDefaultEdition(() -> {
            throw new AssertionError("one edition needs no default");
        })).isSameAs(ofNovel);
    }

    @Test
    void theListOfAWorkOfTwoEditionsIsThatOfItsDefaultEdition() {
        ChapterResponse elsewhere = new ChapterResponse(3L, NOVEL_ID, OTHER_EDITION_ID, 1, "One", null, Instant.EPOCH);
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, elsewhere, SECOND));
        ChapterIndexService.ChapterIndex ofNovel = index.of(NOVEL_ID);

        ChapterIndexService.ChapterIndex ofDefault = ofNovel.ofDefaultEdition(() -> OTHER_EDITION_ID);

        assertThat(ofDefault.chapters()).containsExactly(elsewhere);
        assertThat(ofDefault.tag()).isEqualTo(ofNovel.tag());
    }

    @Test
    void aMergeMakesTheListsOfBothWorksReadAgain() {
        when(chapters.summaries(anyLong())).thenReturn(List.of(FIRST));
        index.of(NOVEL_ID);
        index.of(OTHER_EDITION_ID);

        index.onWorksMerged(new WorksMergedEvent(NOVEL_ID, OTHER_EDITION_ID));
        index.of(NOVEL_ID);
        index.of(OTHER_EDITION_ID);

        verify(chapters, times(2)).summaries(NOVEL_ID);
        verify(chapters, times(2)).summaries(OTHER_EDITION_ID);
    }

    @Test
    void theSameChaptersKeepTheSameTag() {
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST, SECOND));
        String before = index.of(NOVEL_ID).tag();

        index.forget(NOVEL_ID);

        assertThat(index.of(NOVEL_ID).tag()).isEqualTo(before);
    }

    @Test
    void aListReadWhileAChapterWasStoredIsNotKept() {
        when(chapters.summaries(NOVEL_ID)).thenAnswer(reading -> {
            index.forget(NOVEL_ID);

            return List.of(FIRST);
        }).thenReturn(List.of(FIRST, SECOND));

        index.of(NOVEL_ID);

        assertThat(index.of(NOVEL_ID).chapters()).containsExactly(FIRST, SECOND);
    }

    @Test
    void aListIsReadAgainOnceItsLifetimeIsOver() {
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST), List.of(FIRST, SECOND));
        index.of(NOVEL_ID);

        now.addAndGet(ChapterIndexService.LIFETIME.toNanos());

        assertThat(index.of(NOVEL_ID).chapters()).containsExactly(FIRST, SECOND);
    }

    @Test
    void theListsLeastRecentlyReadGoFirstOnceTheChaptersKeptPassTheBudget() {
        when(chapters.summaries(anyLong())).thenReturn(List.of(FIRST, SECOND));
        index.of(1L);
        index.of(2L);
        index.of(1L);

        index.of(3L);
        index.of(1L);
        index.of(3L);
        index.of(2L);

        verify(chapters, times(1)).summaries(1L);
        verify(chapters, times(1)).summaries(3L);
        verify(chapters, times(2)).summaries(2L);
    }

    @Test
    void aNovelWithoutChaptersIsReadEachTimeRatherThanKept() {
        when(chapters.summaries(anyLong())).thenReturn(List.of());

        index.of(NOVEL_ID);
        index.of(NOVEL_ID);

        verify(chapters, times(2)).summaries(NOVEL_ID);
    }

    @Test
    void aListReadFromTheSnapshotOfARepeatableReadTransactionIsNotKept() {
        when(chapters.summaries(NOVEL_ID)).thenReturn(List.of(FIRST), List.of(FIRST, SECOND));
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.setCurrentTransactionIsolationLevel(Connection.TRANSACTION_REPEATABLE_READ);

        try {
            index.of(NOVEL_ID);
        } finally {
            TransactionSynchronizationManager.clear();
        }

        assertThat(index.of(NOVEL_ID).chapters()).containsExactly(FIRST, SECOND);
        assertThat(index.of(NOVEL_ID).chapters()).containsExactly(FIRST, SECOND);
        verify(chapters, times(2)).summaries(NOVEL_ID);
    }
}
