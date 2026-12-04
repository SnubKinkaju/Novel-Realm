package com.novelrealm.module.discussion.message;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EmojiValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"🔥", "❤️", "👍🏽", "👨‍👩‍👧", "🇫🇷", "✨"})
    void acceptsAnEmojiWithItsModifiersAndJoiners(String emoji) {
        assertThat(EmojiValidator.sanitize(emoji)).contains(emoji);
    }

    @ParameterizedTest
    @ValueSource(strings = {"  🔥 ", "\t😂\n"})
    void stripsTheSpacesAroundTheEmoji(String padded) {
        assertThat(EmojiValidator.sanitize(padded)).contains(padded.strip());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "a", "lol", "🔥a", "3", "3️⃣", "!", "🔥🔥🔥🔥🔥🔥🔥🔥🔥", "‍"})
    void refusesTextDigitsBlanksAndLongSequences(String raw) {
        assertThat(EmojiValidator.sanitize(raw)).isEmpty();
    }
}
