package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.novelrealm.module.catalog.novel.NovelImportRequest;
import com.novelrealm.module.catalog.novel.NovelStatus;

class SourceNovelResponseTest {

    private static final Instant LAST_CHAPTER_AT = Instant.parse("2026-11-02T08:00:00Z");

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
            "Completed, COMPLETED",
            "finished, COMPLETED",
            "Ended, COMPLETED",
            "end, COMPLETED",
            "completed (season 2), COMPLETED",
            "releasing, ONGOING",
            "Ongoing, ONGOING",
            "hiatus, ONGOING",
            "suspended, ONGOING",
            "'', ONGOING",
            "NULL, ONGOING"})
    void readsTheStatusOfTheSourceByWholeWords(String rawStatus, NovelStatus expected) {
        assertThat(novel(rawStatus).novelStatus()).isEqualTo(expected);
    }

    @Test
    void becomesTheImportOfItsSource() {
        NovelImportRequest imported = novel("completed").toImport("chikari", "/novels/saga");

        assertThat(imported.source()).isEqualTo("chikari");
        assertThat(imported.sourceId()).isEqualTo(42);
        assertThat(imported.sourceSlug()).isEqualTo("saga");
        assertThat(imported.address()).isEqualTo("/novels/saga");
        assertThat(imported.status()).isEqualTo(NovelStatus.COMPLETED);
        assertThat(imported.genres()).containsExactly("Fantasy");
        assertThat(imported.freshness().chapterCount()).isEqualTo(12);
        assertThat(imported.freshness().latestNumber()).isEqualByComparingTo("12");
        assertThat(imported.freshness().lastChapterAt()).isEqualTo(LAST_CHAPTER_AT);
    }

    private static SourceNovelResponse novel(String rawStatus) {
        return new SourceNovelResponse(42, "saga", "Saga", "Author", "Text", null, rawStatus, false, 12,
                new BigDecimal("12"), LAST_CHAPTER_AT, List.of("Fantasy"));
    }
}
