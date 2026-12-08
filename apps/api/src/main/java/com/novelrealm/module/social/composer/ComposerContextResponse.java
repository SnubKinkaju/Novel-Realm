package com.novelrealm.module.social.composer;

import org.jspecify.annotations.Nullable;

/**
 * What the composer needs when it opens: whether the community rules were accepted, whether an image may be attached
 * now, and up to three suggestions drawn from the member's reading, offered as invitations, never published alone.
 */
public record ComposerContextResponse(boolean termsAccepted, boolean imagesAllowed, @Nullable SuggestedChapter chapter,
        @Nullable SuggestedQuote quote, @Nullable SuggestedNovel finished) {

    /** The last chapter read in the last 48 hours. */
    public record SuggestedChapter(long novelId, String novelTitle, @Nullable String coverImageUrl, long chapterId,
            int chapterNumber) {}

    /** The newest quote of the last 7 days that no post carries, with what a card needs to print it. */
    public record SuggestedQuote(long quoteId, long novelId, String novelTitle, @Nullable String coverImageUrl,
            long chapterId, int chapterNumber, String chapterTitle, String quotedText) {}

    /** A completed novel whose last chapter was read in the last 7 days. */
    public record SuggestedNovel(long novelId, String novelTitle, @Nullable String coverImageUrl) {}
}
