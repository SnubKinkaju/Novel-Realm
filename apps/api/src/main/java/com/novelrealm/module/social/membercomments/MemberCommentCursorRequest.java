package com.novelrealm.module.social.membercomments;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.access.SocialErrorKind;
import com.novelrealm.module.social.membercomments.MemberCommentResponse.MemberCommentKind;

/** The position after the last comment of a page: its date, then its kind and id, since both tables number apart. */
record MemberCommentCursorRequest(@Nullable Instant time, String kind, long id) {

    private static final int MAX_LENGTH = 120;

    static MemberCommentCursorRequest parse(@Nullable String cursor) {
        if (cursor == null) {
            return new MemberCommentCursorRequest(null, "", 0);
        }

        if (cursor.length() <= MAX_LENGTH) {
            try {
                String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.US_ASCII).split("\\|", -1);

                if (parts.length == 3) {
                    var time = Instant.parse(parts[0]);
                    var kind = MemberCommentKind.valueOf(parts[1]);
                    long id = Long.parseLong(parts[2]);

                    if (id > 0) {
                        return new MemberCommentCursorRequest(time, kind.name(), id);
                    }
                }
            } catch (IllegalArgumentException | DateTimeException ignored) {
                // A malformed cursor is refused below, as an out-of-range one.
            }
        }

        throw SocialAccessService.invalid(SocialErrorKind.INVALID_COMMENT_CURSOR);
    }

    static String after(MemberCommentResponse comment) {
        String value = comment.createdAt() + "|" + comment.kind().name() + "|" + comment.id();

        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.US_ASCII));
    }
}
