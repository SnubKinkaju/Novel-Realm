package com.novelrealm.module.passage.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

public class AnchorRequestTest {

    private static final long CHAPTER_ID = 4L;
    private static final String HASH = "0123456789abcdef";
    private static final String OTHER_HASH = "fedcba9876543210";

    @Test
    void givesTheAnchorTheAppWroteWithTheNeighboursItKnows() {
        assertThat(new AnchorRequest(2, HASH, null, OTHER_HASH).anchorIn(CHAPTER_ID))
                .isEqualTo(new Anchor(CHAPTER_ID, 2, HASH, null, OTHER_HASH));
    }

    @Test
    void givesNoAnchorWhenTheAppSentNoHash() {
        assertThatThrownBy(() -> new AnchorRequest(2, null, null, null).anchorIn(CHAPTER_ID))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER));
    }

    @Test
    void refusesAHashOfAnotherShape() {
        for (String malformed : new String[]{"0123456789ABCDEF", "0123456789abcde", "0123456789abcdef0", "g123456789abcdef"}) {
            assertThatThrownBy(() -> new AnchorRequest(0, malformed, null, null))
                    .isInstanceOfSatisfying(ApiException.class, error ->
                            assertThat(error.code()).isEqualTo(PassageErrorKind.ANCHOR_INVALID));
        }
    }

    @Test
    void refusesANeighbourWithoutTheHashOfItsBlock() {
        assertThatThrownBy(() -> new AnchorRequest(0, null, HASH, null))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.ANCHOR_INVALID));
        assertThatThrownBy(() -> new AnchorRequest(0, null, null, HASH))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.ANCHOR_INVALID));
    }

    /** The hash the app gives a block of text, for the tests to write anchors as the app sends them. */
    public static final class BlockHashes {

        private BlockHashes() {
        }

        /** The first 16 hexadecimal characters of the SHA-256 of the block, its spaces collapsed and trimmed. */
        public static String of(String block) {
            String normalized = block.strip().replaceAll("\\s+", " ");

            try {
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));

                return HexFormat.of().formatHex(digest).substring(0, 16);
            } catch (NoSuchAlgorithmException missing) {
                throw new IllegalStateException("SHA-256 unavailable", missing);
            }
        }
    }
}
