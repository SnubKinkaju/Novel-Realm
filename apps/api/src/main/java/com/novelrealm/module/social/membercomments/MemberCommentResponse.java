package com.novelrealm.module.social.membercomments;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A comment a member wrote under a chapter or on a passage, placed in its novel and chapter for their profile. Past the
 * progress of the viewer it is gated: {@code spoilerHidden} is true and the text, the passage, the GIF and the mentions
 * are absent, while the novel and the chapter stay, so the viewer knows what to read before revealing it.
 * {@code spoiler} says its author marked it as a spoiler, which the clients still veil with one tap once it is open.
 */
public record MemberCommentResponse(
        long id,
        MemberCommentKind kind,
        long novelId,
        String novelTitle,
        @Nullable String novelCoverUrl,
        long chapterId,
        int chapterNumber,
        String chapterTitle,
        @Nullable Integer blockIndex,
        @Nullable String passageExcerpt,
        @Nullable String body,
        @Nullable String gifUrl,
        @Nullable String gifPreviewUrl,
        List<MemberMentionResponse> mentions,
        boolean reply,
        boolean edited,
        long likes,
        long replyCount,
        Instant createdAt,
        boolean spoilerHidden,
        boolean spoiler
) {

    public enum MemberCommentKind { CHAPTER, PASSAGE }

    public record MemberMentionResponse(long userId, String handle, String pseudo) {}
}
