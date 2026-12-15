package com.novelrealm.module.passage.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

class AnchorRequestTest {

    private static final long CHAPTER_ID = 4L;
    private static final String HASH = "0123456789abcdef";
    private static final String OTHER_HASH = "fedcba9876543210";

    @Test
    void givesTheAnchorTheAppWroteWithTheNeighboursItKnows() {
        assertThat(new AnchorRequest(2, HASH, null, OTHER_HASH).sentAnchor(CHAPTER_ID))
                .contains(new Anchor(CHAPTER_ID, 2, HASH, null, OTHER_HASH));
    }

    @Test
    void givesNoAnchorWhenTheAppSentNoHash() {
        assertThat(AnchorRequest.unhashed(2).sentAnchor(CHAPTER_ID)).isEmpty();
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
}
