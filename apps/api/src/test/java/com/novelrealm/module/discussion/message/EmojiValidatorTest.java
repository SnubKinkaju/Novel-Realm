package com.novelrealm.module.discussion.message;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EmojiValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"🔥", "❤️", "👍🏽", "👨‍👩‍👧", "🇫🇷", "✨", "🫡", "#️⃣", "1️⃣", "‼️", "ℹ️", "〽️",
        "👩🏻‍❤️‍💋‍👨🏼", "🏴󠁧󠁢󠁳󠁣󠁴󠁿"})
    void acceptsEveryEmojiOfTheRecommendedSet(String emoji) {
        assertThat(EmojiValidator.sanitize(emoji)).contains(emoji);
    }

    @ParameterizedTest
    @ValueSource(strings = {"  🔥 ", "\t😂\n"})
    void stripsTheSpacesAroundTheEmoji(String padded) {
        assertThat(EmojiValidator.sanitize(padded)).contains(padded.strip());
    }

    @Test
    void qualifiesAnEmojiSentWithoutItsPresentationSelector() {
        assertThat(EmojiValidator.sanitize("❤")).contains("❤️");
        assertThat(EmojiValidator.sanitize("❤︎")).contains("❤️");
        assertThat(EmojiValidator.sanitize("☺")).contains("☺️");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "a", "abc", "lol", "🔥a", "❤a", "3", "!", "😂😂", "🔥🔥🔥🔥🔥🔥🔥🔥🔥", "‍", "🏻"})
    void refusesTextDigitsBlanksComponentsAndSeveralEmoji(String raw) {
        assertThat(EmojiValidator.sanitize(raw)).isEmpty();
    }
}
