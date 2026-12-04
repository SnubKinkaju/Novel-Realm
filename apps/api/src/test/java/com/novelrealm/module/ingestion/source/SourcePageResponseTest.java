package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class SourcePageResponseTest {

    @Test
    void hasMoreUntilItsItemsReachTheTotal() {
        assertThat(new SourcePageResponse<>(List.of("one", "two"), 3, 0, 2).hasMore()).isTrue();
        assertThat(new SourcePageResponse<>(List.of("three"), 3, 2, 2).hasMore()).isFalse();
    }
}
