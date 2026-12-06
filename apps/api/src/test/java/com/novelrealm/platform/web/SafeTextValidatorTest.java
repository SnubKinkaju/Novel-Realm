package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SafeTextValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "Ombre", "🔥 feu", "a\u0001b", "tab\tand\nline"})
    void acceptsTextWithoutNulOrLoneSurrogate(String text) {
        assertThat(SafeTextValidator.isSafe(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"a\0b", "\0", "a\uD83Db", "a\uDD25b", "\uDD25\uD83D", "end\uD83D"})
    void refusesANulOrHalfOfASurrogatePair(String text) {
        assertThat(SafeTextValidator.isSafe(text)).isFalse();
    }
}
