package com.novelrealm.module.discussion.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.novelrealm.platform.web.ApiException;

class GifUrlValidatorTest {

    private static final String PROVIDER_URL = "https://static.klipy.com/ii/abc/sm.gif";

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void noUrlMeansNoGif(String raw) {
        assertThat(GifUrlValidator.requireProviderUrl(raw)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {PROVIDER_URL, "https://klipy.com/sm.gif"})
    void acceptsAnHttpsUrlOfTheProvider(String url) {
        assertThat(GifUrlValidator.requireProviderUrl(url)).contains(url);
    }

    @Test
    void stripsTheSpacesAroundTheUrl() {
        assertThat(GifUrlValidator.requireProviderUrl("  " + PROVIDER_URL + " ")).contains(PROVIDER_URL);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://static.klipy.com/sm.gif",
        "https://evil.example/sm.gif",
        "https://notklipy.com/sm.gif",
        "https://klipy.com.evil.example/sm.gif",
        "/relative/sm.gif"
    })

    void refusesAUrlFromElsewhere(String url) {
        assertThatThrownBy(() -> GifUrlValidator.requireProviderUrl(url))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(DiscussionErrorKind.GIF_NOT_FROM_PICKER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void refusesAMalformedUrl() {
        assertThatThrownBy(() -> GifUrlValidator.requireProviderUrl("https://static.klipy.com/a b|c"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(DiscussionErrorKind.GIF_URL_INVALID);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }
}
