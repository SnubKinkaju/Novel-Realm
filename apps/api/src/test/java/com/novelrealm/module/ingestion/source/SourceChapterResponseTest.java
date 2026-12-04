package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class SourceChapterResponseTest {

    @Test
    void holdsNothingToStoreWhenLockedOrBlank() {
        assertThat(new SourceChapterResponse(BigDecimal.ONE, "One", "Text", true).isEmptyOrLocked()).isTrue();
        assertThat(new SourceChapterResponse(BigDecimal.ONE, "One", " ", false).isEmptyOrLocked()).isTrue();
        assertThat(new SourceChapterResponse(BigDecimal.ONE, "One", "Text", false).isEmptyOrLocked()).isFalse();
    }
}
