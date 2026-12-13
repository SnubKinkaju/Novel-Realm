package com.novelrealm.module.discussion.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.discussion.message.GifUrlValidator.GifAttachment;
import com.novelrealm.platform.web.ApiException;

class GifUrlValidatorAttachmentTest {

    private static final String GIF = "https://static.klipy.com/ii/abc/sm.gif";
    private static final String STILL = "https://static.klipy.com/ii/abc/sm.jpg";

    @Test
    void theAnimationStandsForAMissingStill() {
        assertThat(GifAttachment.attached(GIF, null)).contains(new GifAttachment(GIF, GIF, null, null, null));
    }

    @Test
    void noUrlAttachesNothing() {
        assertThat(GifAttachment.attached(null, STILL)).isEmpty();
    }

    @Test
    void refusesAStillFromElsewhere() {
        assertThatThrownBy(() -> GifAttachment.attached(GIF, "https://evil.example/sm.jpg"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(DiscussionErrorKind.GIF_NOT_FROM_PICKER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void aBlankIdCountsAsNone() {
        GifAttachment gif = GifAttachment.attached(GIF, STILL).orElseThrow().describedAs("  ", 220, 160);

        assertThat(gif).isEqualTo(new GifAttachment(GIF, STILL, null, 220, 160));
    }

    @Test
    void theFavoriteKeyIsTheProviderIdWhenKept() {
        assertThat(GifAttachment.favoriteKey(GIF, "happy-cat")).isEqualTo("happy-cat");
    }

    @Test
    void aGifKeptWithoutItsIdGetsTheSameKeyFromItsUrlEachTime() {
        String key = GifAttachment.favoriteKey(GIF, null);

        assertThat(key).startsWith("url-").hasSize(36).isEqualTo(GifAttachment.favoriteKey(GIF, null));
        assertThat(GifAttachment.favoriteKey(STILL, null)).isNotEqualTo(key);
    }

    @Test
    void aGifFromElsewhereOrNoneHasNoKey() {
        assertThat(GifAttachment.favoriteKey("https://media.giphy.com/cat.gif", null)).isNull();
        assertThat(GifAttachment.favoriteKey(null, null)).isNull();
    }
}
