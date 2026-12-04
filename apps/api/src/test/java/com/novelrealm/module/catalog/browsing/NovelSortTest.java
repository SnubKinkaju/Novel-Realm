package com.novelrealm.module.catalog.browsing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NovelSortTest {

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
            "title, TITLE",
            "Popularity, POPULARITY",
            "RATING, RATING",
            "recent, RECENT",
            "unknown, RECENT",
            "'', RECENT",
            "NULL, RECENT"})
    void parsesTheRequestedOrderIgnoringCase(String requested, NovelSort expected) {
        assertThat(NovelSort.parse(requested)).isEqualTo(expected);
    }
}
