package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class SourceFreshnessProjectionTest {

    private static final Instant LAST_CHAPTER_AT = Instant.parse("2026-11-02T08:00:00Z");

    @Test
    void readsTheSameLatestNumberWhateverItsScale() {
        SourceFreshnessProjection stored = new SourceFreshnessProjection(23, new BigDecimal("23.00"), LAST_CHAPTER_AT);

        assertThat(stored.sameAs(new SourceFreshnessProjection(23, new BigDecimal("23"), LAST_CHAPTER_AT))).isTrue();
    }

    @Test
    void movesWithAnyOfItsSignals() {
        SourceFreshnessProjection stored = new SourceFreshnessProjection(23, new BigDecimal("23"), LAST_CHAPTER_AT);

        assertThat(stored.sameAs(new SourceFreshnessProjection(24, new BigDecimal("23"), LAST_CHAPTER_AT))).isFalse();
        assertThat(stored.sameAs(new SourceFreshnessProjection(23, new BigDecimal("23.5"), LAST_CHAPTER_AT))).isFalse();
        assertThat(stored.sameAs(
                new SourceFreshnessProjection(23, new BigDecimal("23"), LAST_CHAPTER_AT.plusSeconds(1)))).isFalse();
    }

    @Test
    void neverMatchesTheFreshnessOfANovelThatHadNone() {
        SourceFreshnessProjection none = new SourceFreshnessProjection(null, null, null);

        assertThat(none.sameAs(new SourceFreshnessProjection(0, null, null))).isFalse();
        assertThat(none.sameAs(new SourceFreshnessProjection(null, null, null))).isTrue();
    }
}
