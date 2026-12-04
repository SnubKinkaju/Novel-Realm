package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class SourceChapterEntryResponseTest {

    @Test
    void numbersAWholeChapterWhateverItsScale() {
        assertThat(new SourceChapterEntryResponse(new BigDecimal("12.00"), "").chapterNumber()).hasValue(12);
    }

    @Test
    void cannotNumberADecimalChapter() {
        assertThat(new SourceChapterEntryResponse(new BigDecimal("1.5"), "").chapterNumber()).isEmpty();
        assertThat(new SourceChapterEntryResponse(new BigDecimal("12.50"), "").chapterNumber()).isEmpty();
    }
}
