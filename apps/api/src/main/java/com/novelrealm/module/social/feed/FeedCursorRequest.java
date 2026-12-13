package com.novelrealm.module.social.feed;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.access.SocialErrorKind;

record FeedCursorRequest(@Nullable OffsetDateTime time, long id) {

    static FeedCursorRequest parse(@Nullable String cursor) {
        if (cursor == null) {
            return new FeedCursorRequest(null, 0);
        }

        if (cursor.length() <= 100) {
            try {
                String value = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.US_ASCII);
                int split = value.indexOf('|');

                if (split > 0) {
                    var time = OffsetDateTime.parse(value.substring(0, split));
                    long id = Long.parseLong(value.substring(split + 1));

                    if (id > 0 && time.getYear() > 0 && time.getYear() <= 9999) {
                        return new FeedCursorRequest(time, id);
                    }
                }
            } catch (IllegalArgumentException | DateTimeException ignored) {
                // A malformed cursor is refused below, as an out-of-range one.
            }
        }

        throw SocialAccessService.invalid(SocialErrorKind.INVALID_POST_CURSOR);
    }

    static String after(SocialPostResponse post) {
        String value = post.publishedAt().atOffset(ZoneOffset.UTC) + "|" + post.id();

        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.US_ASCII));
    }
}
