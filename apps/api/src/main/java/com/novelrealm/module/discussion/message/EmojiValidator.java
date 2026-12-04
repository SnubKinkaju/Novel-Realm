package com.novelrealm.module.discussion.message;

import java.util.Optional;

/**
 * Accepts a string made of emoji and nothing else, for the reactions on messages and on passages. Both open the full
 * emoji keyboard, so no list can be compared against: a modified client could otherwise post any text as a reaction
 * that everyone sees. The caller turns a refusal into the error of its own module.
 */
public final class EmojiValidator {

    /** A composed emoji (flag, family, skin tone) fits well below this many code points; longer is text. */
    private static final int MAX_EMOJI_CODE_POINTS = 8;

    private static final int PICTOGRAPHS_FIRST = 0x1F000;
    private static final int PICTOGRAPHS_LAST = 0x1FAFF;
    private static final int SYMBOLS_AND_DINGBATS_FIRST = 0x2600;
    private static final int SYMBOLS_AND_DINGBATS_LAST = 0x27BF;

    private static final int ZERO_WIDTH_JOINER = 0x200D;
    private static final int EMOJI_PRESENTATION_SELECTOR = 0xFE0F;
    private static final int TEXT_PRESENTATION_SELECTOR = 0xFE0E;
    private static final int SKIN_TONE_FIRST = 0x1F3FB;
    private static final int SKIN_TONE_LAST = 0x1F3FF;
    private static final int COMBINING_MARK_FIRST = 0x20E0;
    private static final int COMBINING_MARK_LAST = 0x20FF;
    private static final int TAG_FIRST = 0xE0020;
    private static final int TAG_LAST = 0xE007F;

    private EmojiValidator() {
    }

    /** The stripped emoji, or empty when the string is blank, too long, or holds a letter, digit or punctuation. */
    public static Optional<String> sanitize(String raw) {
        String emoji = raw == null ? "" : raw.strip();
        int[] codePoints = emoji.codePoints().toArray();

        if (codePoints.length == 0 || codePoints.length > MAX_EMOJI_CODE_POINTS) {
            return Optional.empty();
        }

        boolean anyEmoji = false;

        for (int codePoint : codePoints) {
            if (isEmojiScalar(codePoint)) {
                anyEmoji = true;
            } else if (!isModifierOrJoiner(codePoint)) {
                return Optional.empty();
            }
        }

        return anyEmoji ? Optional.of(emoji) : Optional.empty();
    }

    // A keycap emoji starts with an ASCII digit, which is neither a scalar nor a modifier: it is refused here, as a
    // bare digit must be.
    private static boolean isEmojiScalar(int codePoint) {
        int type = Character.getType(codePoint);

        return type == Character.OTHER_SYMBOL
                || type == Character.MATH_SYMBOL
                || within(codePoint, PICTOGRAPHS_FIRST, PICTOGRAPHS_LAST)
                || within(codePoint, SYMBOLS_AND_DINGBATS_FIRST, SYMBOLS_AND_DINGBATS_LAST);
    }

    private static boolean isModifierOrJoiner(int codePoint) {
        return codePoint == ZERO_WIDTH_JOINER
                || codePoint == EMOJI_PRESENTATION_SELECTOR
                || codePoint == TEXT_PRESENTATION_SELECTOR
                || within(codePoint, SKIN_TONE_FIRST, SKIN_TONE_LAST)
                || within(codePoint, COMBINING_MARK_FIRST, COMBINING_MARK_LAST)
                || within(codePoint, TAG_FIRST, TAG_LAST);
    }

    private static boolean within(int codePoint, int first, int last) {
        return codePoint >= first && codePoint <= last;
    }
}
