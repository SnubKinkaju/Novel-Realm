package com.novelrealm.module.reading.history;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;

class HistorySortTest {

    @ParameterizedTest
    @CsvSource({"novel, NOVEL", "NOVEL, NOVEL", "Novel, NOVEL", "date, DATE", "title, DATE", "'', DATE"})
    void readsTheOrderOfARequestCaseIgnoredWithTheDateByDefault(String parameter, HistorySort expected) {
        assertThat(HistorySort.fromParameter(parameter)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    void ordersByDateWithoutAParameter(String parameter) {
        assertThat(HistorySort.fromParameter(parameter)).isEqualTo(HistorySort.DATE);
    }
}
