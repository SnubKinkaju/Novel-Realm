package com.novelrealm.module.sync.batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/** The characters no text may hold become U+FFFD inside the strings of a body, and nothing else changes. */
class SyncBodyFilterTest {

    @Test
    void aNulAndALoneHalfOfASurrogatePairBecomeReplacements() {
        assertThat(safe("{\"name\": \"a\\u0000b\\ud83dc\\udc00\"}"))
                .isEqualTo("{\"name\": \"a\\ufffdb\\ufffdc\\ufffd\"}");
    }

    @Test
    void aWholeSurrogatePairAnEscapedBackslashAndOtherEscapesStay() {
        String body = "{\"name\": \"\\ud83d\\ude00 \\\\u0000 \\n \\\" \\u00e9\"}";

        assertThat(safe(body)).isEqualTo(body);
    }

    @Test
    void aSurrogateWrittenRawInUtf8BecomesAReplacement() {
        byte[] body = {'"', (byte) 0xED, (byte) 0xA0, (byte) 0xBD, '"'};

        assertThat(SyncBodyFilter.withSafeText(body)).containsExactly('"', (byte) 0xEF, (byte) 0xBF, (byte) 0xBD, '"');
    }

    private static String safe(String body) {
        return new String(SyncBodyFilter.withSafeText(body.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
    }
}
